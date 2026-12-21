package com.onetrip.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.onetrip.config.MediaProperties;
import com.onetrip.dto.MediaItemResponse;
import com.onetrip.dto.MediaSignRequest;
import com.onetrip.dto.MediaSignResponse;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.security.MembershipAuthorization;
import org.springframework.stereotype.Service;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

@Service
public class MediaSigningService {

    private final S3Presigner presigner;
    private final S3Client s3Client;
    private final MediaProperties props;
    private final MembershipAuthorization membershipAuthorization;

    public MediaSigningService(
            S3Presigner presigner,
            S3Client s3Client,
            MediaProperties props,
            MembershipAuthorization membershipAuthorization
    ) {
        this.presigner = presigner;
        this.s3Client = s3Client;
        this.props = props;
        this.membershipAuthorization = membershipAuthorization;
    }

    public MediaSignResponse signTripPhotoUpload(
            UUID tripId,
            UUID currentUserId,
            MediaSignRequest req
    ) {
        requireBucketConfigured();
        membershipAuthorization.requireActiveMember(currentUserId, tripId);
        validateContentType(req.contentType());

        String safeName = sanitizeFileName(req.fileName());
        String objectKey = photoPrefix(tripId) + currentUserId + "/"
                + Instant.now().toEpochMilli() + "-" + UUID.randomUUID() + "-" + safeName;

        Duration ttl = presignTtl();

        PutObjectRequest put = PutObjectRequest.builder()
                .bucket(props.getBucket())
                .key(objectKey)
                .contentType(req.contentType())
                .build();

        PutObjectPresignRequest presignReq = PutObjectPresignRequest.builder()
                .signatureDuration(ttl)
                .putObjectRequest(put)
                .build();

        PresignedPutObjectRequest presigned = presigner.presignPutObject(presignReq);

        Map<String, String> headers = new HashMap<>();
        presigned.signedHeaders().forEach((name, values) -> {
            headers.put(name, values == null || values.isEmpty() ? "" : values.get(0));
        });

        String publicUrl = null;
        if (props.getPublicBaseUrl() != null && !props.getPublicBaseUrl().isBlank()) {
            publicUrl = props.getPublicBaseUrl().replaceAll("/+$", "") + "/" + objectKey;
        }

        return new MediaSignResponse(
                tripId,
                objectKey,
                "PUT",
                presigned.url().toString(),
                headers,
                Instant.now().plus(ttl),
                publicUrl
        );
    }

    public List<MediaItemResponse> listTripMedia(UUID tripId, UUID currentUserId) {
        requireBucketConfigured();
        membershipAuthorization.requireActiveMember(currentUserId, tripId);

        String prefix = photoPrefix(tripId);
        List<MediaItemResponse> media = new ArrayList<>();

        ListObjectsV2Request request = ListObjectsV2Request.builder()
                .bucket(props.getBucket())
                .prefix(prefix)
                .build();

        try {
        for (S3Object object : s3Client.listObjectsV2Paginator(request).contents()) {
            if (object.key() == null || object.key().endsWith("/")) {
                continue;
            }

            String fileName = extractFileName(object.key());
            String contentType = inferContentType(fileName);
            Instant uploadedAt = object.lastModified();

            media.add(new MediaItemResponse(
                    object.key(),
                    fileName,
                    contentType,
                    object.size() == null ? 0L : object.size(),
                    uploadedAt,
                    presignedGetUrl(object.key(), fileName, contentType, false),
                    presignedGetUrl(object.key(), fileName, contentType, true),
                    extractUploaderId(object.key(), prefix)
            ));
        }
        } catch (NoSuchBucketException e) {
            // If the bucket doesn't exist, return an empty list instead of throwing an error.
            return List.of();
        }

        media.sort(Comparator.comparing(
                MediaItemResponse::uploadedAt,
                Comparator.nullsLast(Comparator.reverseOrder())
        ));

        return media;
    }

    /**
     * Deletes one photo or video. Every key holds the id of the person who uploaded it, so a key that
     * is not under the caller's own folder for this trip is refused.
     *
     * @throws AccessDeniedException if the caller is not a member, or did not upload the file
     */
    public void deleteTripMedia(UUID tripId, UUID currentUserId, String objectKey) {
        requireBucketConfigured();
        membershipAuthorization.requireActiveMember(currentUserId, tripId);

        String ownFolder = photoPrefix(tripId) + currentUserId + "/";
        if (objectKey == null || !objectKey.startsWith(ownFolder) || objectKey.length() == ownFolder.length()
                || objectKey.contains("..")) {
            throw new AccessDeniedException("Only the person who added this photo can delete it");
        }

        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(props.getBucket())
                .key(objectKey)
                .build());
    }

    static String photoPrefix(UUID tripId) {
        return "trips/" + tripId + "/photos/";
    }

    /** The uploader's user id is the folder name right after the trip's photo prefix; null if the key is not in that shape. */
    static String extractUploaderId(String objectKey, String prefix) {
        if (!objectKey.startsWith(prefix)) {
            return null;
        }
        String rest = objectKey.substring(prefix.length());
        int slash = rest.indexOf('/');
        return slash > 0 ? rest.substring(0, slash) : null;
    }

    private String presignedGetUrl(
            String objectKey,
            String fileName,
            String contentType,
            boolean download
    ) {
        String disposition = download ? "attachment" : "inline";

        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(props.getBucket())
                .key(objectKey)
                .responseContentDisposition(disposition + "; filename=\"" + fileName + "\"")
                .responseContentType(contentType)
                .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(presignTtl())
                .getObjectRequest(getObjectRequest)
                .build();

        return presigner.presignGetObject(presignRequest).url().toString();
    }

    private Duration presignTtl() {
        return Duration.ofSeconds(Math.max(30, props.getPresignTtlSeconds()));
    }

    private void requireBucketConfigured() {
        if (props.getBucket() == null || props.getBucket().isBlank()) {
            throw new IllegalStateException("Media bucket not configured (app.media.bucket)");
        }
    }

    private void validateContentType(String contentType) {
        String ct = contentType.toLowerCase(Locale.ROOT).trim();

        if (!(ct.equals("image/jpeg")
                || ct.equals("image/png")
                || ct.equals("image/webp")
                || ct.equals("image/heic")
                || ct.equals("video/mp4"))) {
            throw new IllegalArgumentException("Unsupported contentType: " + contentType);
        }
    }

    private String inferContentType(String fileName) {
        String name = fileName.toLowerCase(Locale.ROOT);

        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) return "image/jpeg";
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".webp")) return "image/webp";
        if (name.endsWith(".heic")) return "image/heic";
        if (name.endsWith(".mp4")) return "video/mp4";

        return "application/octet-stream";
    }

    private String extractFileName(String objectKey) {
        int slash = objectKey.lastIndexOf('/');
        String leaf = slash >= 0 ? objectKey.substring(slash + 1) : objectKey;

        // Keys are timestamp-UUID-originalFileName.
        int firstDash = leaf.indexOf('-');
        int nameStart = firstDash + 1 + 36 + 1;
        if (firstDash >= 0 && leaf.length() > nameStart) {
            return leaf.substring(nameStart);
        }

        return leaf;
    }

    private String sanitizeFileName(String fileName) {
        String name = fileName.trim().replace("\\", "/");
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }

        name = name.replaceAll("[^a-zA-Z0-9._-]", "_");

        if (name.isBlank()) return "upload";
        if (name.length() > 120) return name.substring(0, 120);
        return name;
    }
}