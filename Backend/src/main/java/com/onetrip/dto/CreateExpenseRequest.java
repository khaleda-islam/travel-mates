package com.onetrip.dto;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.exc.InputCoercionException;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.onetrip.exception.InvalidExpenseRequestException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * US-008 / FR-007 and US-009 / FR-008: request body for an expense. Money is whole integer cents.
 *
 * <p>Even split is the default. {@code splitMode: "CUSTOM"} plus {@code splits} states exactly how
 * many cents each participant owes; members left out of {@code splits} owe nothing. Any field that
 * is not listed here is rejected with 400 instead of being silently ignored.
 *
 * <p>Written as a class rather than a record because Jackson 2.17 (Spring Boot 3.3) cannot reject
 * unknown fields on a record without changing the global ObjectMapper settings.
 */
public final class CreateExpenseRequest {

    /** EVEN is the default when the client does not send a mode. */
    public enum SplitMode {
        EVEN, CUSTOM
    }

    @NotBlank(message = "Describe what the expense was for.")
    @Size(max = 255, message = "Keep the description to 255 characters or fewer.")
    private final String description;

    @NotNull(message = "Enter the amount in cents.")
    @Positive(message = "The amount must be greater than zero.")
    private final Long amountCents;

    @NotNull(message = "Pick the date of the expense.")
    private final LocalDate expenseDate;

    @NotNull(message = "Pick who paid.")
    private final UUID payerMemberId;

    @NotBlank(message = "Send a unique request id so a retry never creates a duplicate.")
    @Size(max = 255, message = "Keep the request id to 255 characters or fewer.")
    private final String idempotencyKey;

    private final SplitMode splitMode;

    @Valid
    private final List<SplitShare> splits;

    @JsonCreator
    public CreateExpenseRequest(
            @JsonProperty("description") String description,
            @JsonProperty("amountCents") @JsonDeserialize(using = WholeCentsDeserializer.class) Long amountCents,
            @JsonProperty("expenseDate") LocalDate expenseDate,
            @JsonProperty("payerMemberId") UUID payerMemberId,
            @JsonProperty("idempotencyKey") String idempotencyKey,
            @JsonProperty("splitMode") SplitMode splitMode,
            @JsonProperty("splits") List<SplitShare> splits) {
        this.description = description;
        this.amountCents = amountCents;
        this.expenseDate = expenseDate;
        this.payerMemberId = payerMemberId;
        this.idempotencyKey = idempotencyKey;
        this.splitMode = splitMode;
        this.splits = splits;
    }

    /** Even-split request: no splitMode and no splits. */
    public CreateExpenseRequest(String description, Long amountCents, LocalDate expenseDate,
                                UUID payerMemberId, String idempotencyKey) {
        this(description, amountCents, expenseDate, payerMemberId, idempotencyKey, null, null);
    }

    public String description() {
        return description;
    }

    /** Only call after validation; the amount is then non-null and positive. */
    public long amountCents() {
        return amountCents;
    }

    public LocalDate expenseDate() {
        return expenseDate;
    }

    public UUID payerMemberId() {
        return payerMemberId;
    }

    public String idempotencyKey() {
        return idempotencyKey;
    }

    /** Never null: a missing splitMode means EVEN. */
    public SplitMode splitMode() {
        return splitMode == null ? SplitMode.EVEN : splitMode;
    }

    /** Null unless the client sent a splits array. */
    public List<SplitShare> splits() {
        return splits;
    }

    @JsonIgnore
    @AssertTrue(message = "Custom amounts need splitMode CUSTOM. Send splitMode CUSTOM with splits, "
            + "or remove splits to split the expense evenly.")
    public boolean isSplitsAllowedForMode() {
        return splits == null || splitMode() == SplitMode.CUSTOM;
    }

    @JsonIgnore
    @AssertTrue(message = "A custom split needs at least one member in splits. "
            + "Add who owes what, or use splitMode EVEN.")
    public boolean isCustomModeHasSplits() {
        return splitMode() != SplitMode.CUSTOM || (splits != null && !splits.isEmpty());
    }

    /** Called by Jackson for every property not declared above. */
    @JsonAnySetter
    public void rejectUnknownField(String name, Object value) {
        throw new InvalidExpenseRequestException(
                "Only description, amountCents, expenseDate, payerMemberId, idempotencyKey, "
                        + "splitMode and splits are accepted.");
    }

    /** One participant's exact share of a custom split. Amounts are whole cents, never dollars. */
    public static final class SplitShare {

        @NotNull(message = "Pick a member for every custom amount.")
        private final UUID memberId;

        @NotNull(message = "Enter each custom amount in cents.")
        @Positive(message = "Each custom amount must be greater than zero. Leave a member out of splits instead of entering 0.")
        private final Long shareCents;

        @JsonCreator
        public SplitShare(
                @JsonProperty("memberId") UUID memberId,
                @JsonProperty("shareCents") @JsonDeserialize(using = WholeCentsDeserializer.class) Long shareCents) {
            this.memberId = memberId;
            this.shareCents = shareCents;
        }

        public UUID memberId() {
            return memberId;
        }

        /** Null only if the request was not validated. */
        public Long shareCents() {
            return shareCents;
        }

        @JsonAnySetter
        public void rejectUnknownField(String name, Object value) {
            throw new InvalidExpenseRequestException(
                    "Each entry in splits accepts only memberId and shareCents (whole cents).");
        }
    }

    /** Accepts only a JSON whole number, so 10.5 or "100" is rejected instead of rounded or converted. */
    public static final class WholeCentsDeserializer extends JsonDeserializer<Long> {
        @Override
        public Long deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (parser.currentToken() != JsonToken.VALUE_NUMBER_INT) {
                throw new InvalidExpenseRequestException(
                        "Enter the amount as a whole number of cents, for example 1250 for $12.50.");
            }
            try {
                return parser.getLongValue();
            } catch (InputCoercionException ex) {
                throw new InvalidExpenseRequestException("That amount is too large. Enter a smaller amount.");
            }
        }
    }
}
