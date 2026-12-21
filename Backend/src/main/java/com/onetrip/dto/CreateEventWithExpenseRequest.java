package com.onetrip.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.exc.InputCoercionException;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.onetrip.exception.InvalidExpenseRequestException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.io.IOException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * US-014: one transaction creates a calendar event and an equal-split expense.
 */
public final class CreateEventWithExpenseRequest {

    @NotBlank(message = "Give the event a title.")
    @Size(max = 100, message = "Keep the title under 100 characters.")
    private final String title;

    @NotNull(message = "Add a start time for the event.")
    private final OffsetDateTime startAt;

    @NotNull(message = "Add an end time for the event.")
    private final OffsetDateTime endAt;

    @Size(max = 150, message = "Keep the location under 150 characters.")
    private final String location;

    @Size(max = 1000, message = "Keep the notes under 1000 characters.")
    private final String notes;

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

    @JsonCreator
    public CreateEventWithExpenseRequest(
            @JsonProperty("title") String title,
            @JsonProperty("startAt") OffsetDateTime startAt,
            @JsonProperty("endAt") OffsetDateTime endAt,
            @JsonProperty("location") String location,
            @JsonProperty("notes") String notes,
            @JsonProperty("description") String description,
            @JsonProperty("amountCents") @JsonDeserialize(using = WholeCentsDeserializer.class) Long amountCents,
            @JsonProperty("expenseDate") LocalDate expenseDate,
            @JsonProperty("payerMemberId") UUID payerMemberId,
            @JsonProperty("idempotencyKey") String idempotencyKey) {
        this.title = title;
        this.startAt = startAt;
        this.endAt = endAt;
        this.location = location;
        this.notes = notes;
        this.description = description;
        this.amountCents = amountCents;
        this.expenseDate = expenseDate;
        this.payerMemberId = payerMemberId;
        this.idempotencyKey = idempotencyKey;
    }

    public String title() { return title; }
    public OffsetDateTime startAt() { return startAt; }
    public OffsetDateTime endAt() { return endAt; }
    public String location() { return location; }
    public String notes() { return notes; }
    public String description() { return description; }
    public long amountCents() { return amountCents; }
    public LocalDate expenseDate() { return expenseDate; }
    public UUID payerMemberId() { return payerMemberId; }
    public String idempotencyKey() { return idempotencyKey; }

    @JsonAnySetter
    public void rejectUnknownField(String name, Object value) {
        throw new InvalidExpenseRequestException(
                "Only event and equal-split expense fields are accepted for this request.");
    }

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
