package com.onetrip.service;

import com.onetrip.config.MediaProperties;
import com.onetrip.exception.AccessDeniedException;
import com.onetrip.security.MembershipAuthorization;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

// Deleting a photo: only the person who uploaded it, and only while still a member of the trip
@ExtendWith(MockitoExtension.class)
class MediaSigningServiceTest {

    private final UUID tripId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @Mock
    private S3Presigner presigner;
    @Mock
    private S3Client s3Client;
    @Mock
    private MembershipAuthorization membershipAuthorization;

    private MediaSigningService service;

    @BeforeEach
    void setUp() {
        MediaProperties props = new MediaProperties();
        props.setBucket("test-bucket");
        service = new MediaSigningService(presigner, s3Client, props, membershipAuthorization);
    }

    private String keyFor(UUID uploader) {
        return "trips/" + tripId + "/photos/" + uploader + "/1700000000000-" + UUID.randomUUID() + "-beach.jpg";
    }

    @Test
    @DisplayName("the uploader can delete their own photo")
    void delete_Uploader_RemovesObject() {
        String key = keyFor(userId);

        service.deleteTripMedia(tripId, userId, key);

        ArgumentCaptor<DeleteObjectRequest> captor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client).deleteObject(captor.capture());
        assertThat(captor.getValue().bucket()).isEqualTo("test-bucket");
        assertThat(captor.getValue().key()).isEqualTo(key);
    }

    @Test
    @DisplayName("someone else's photo cannot be deleted")
    void delete_OtherUsersPhoto_Denied() {
        String key = keyFor(UUID.randomUUID());

        assertThrows(AccessDeniedException.class, () -> service.deleteTripMedia(tripId, userId, key));

        verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    @DisplayName("a photo from another trip cannot be deleted through this trip")
    void delete_PhotoFromAnotherTrip_Denied() {
        String key = "trips/" + UUID.randomUUID() + "/photos/" + userId + "/1700000000000-x-beach.jpg";

        assertThrows(AccessDeniedException.class, () -> service.deleteTripMedia(tripId, userId, key));

        verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    @DisplayName("a missing key, a bare folder and a key with dot-dot are refused")
    void delete_BadKeys_Denied() {
        String ownFolder = "trips/" + tripId + "/photos/" + userId + "/";

        assertThrows(AccessDeniedException.class, () -> service.deleteTripMedia(tripId, userId, null));
        assertThrows(AccessDeniedException.class, () -> service.deleteTripMedia(tripId, userId, ownFolder));
        assertThrows(AccessDeniedException.class,
                () -> service.deleteTripMedia(tripId, userId, ownFolder + "../" + UUID.randomUUID() + "/a.jpg"));

        verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    @DisplayName("someone who is not a member of the trip cannot delete anything")
    void delete_NonMember_Denied() {
        doThrow(new AccessDeniedException("not a member"))
                .when(membershipAuthorization).requireActiveMember(userId, tripId);

        assertThrows(AccessDeniedException.class, () -> service.deleteTripMedia(tripId, userId, keyFor(userId)));

        verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    @DisplayName("the uploader id is read from the folder name in the key")
    void extractUploaderId() {
        String prefix = MediaSigningService.photoPrefix(tripId);

        assertThat(MediaSigningService.extractUploaderId(keyFor(userId), prefix)).isEqualTo(userId.toString());
        assertThat(MediaSigningService.extractUploaderId("trips/other/photos/x.jpg", prefix)).isNull();
        assertThat(MediaSigningService.extractUploaderId(prefix + "loose-file.jpg", prefix)).isNull();
    }
}
