"use client";

import { useState, type FormEvent } from "react";
import { Button } from "@/components/ui/Button";
import { SelectField } from "@/components/ui/SelectField";
import { noticeClass } from "@/components/ui/styles";
import { TextField } from "@/components/ui/TextField";
import {
  describeTripError,
  useCities,
  useCountries,
  type CreateTripInput,
  type TripFieldErrors,
} from "./useTrips";

const NAME_MAX = 100;

export type TripFormValues = {
  name: string;
  countryId: string; // "" while nothing is chosen; otherwise the id as text, as a <select> holds it
  cityId: string;
  startDate: string;
  endDate: string;
};

export const emptyTripForm: TripFormValues = {
  name: "",
  countryId: "",
  cityId: "",
  startDate: "",
  endDate: "",
};

// Same limits as the backend's CreateTripRequest, checked here first so mistakes show instantly.
function validate(form: TripFormValues): TripFieldErrors {
  const errors: TripFieldErrors = {};
  const name = form.name.trim();
  if (!name) errors.name = "Give your trip a name.";
  else if (name.length > NAME_MAX)
    errors.name = `Keep the name under ${NAME_MAX} characters.`;
  if (form.endDate && !form.startDate)
    errors.startDate = "Add a start date too, or clear the end date.";
  if (form.startDate && form.endDate && form.endDate < form.startDate) {
    errors.endDate = "The end date can't be before the start date.";
  }
  return errors;
}

function toRequest(form: TripFormValues): CreateTripInput {
  const request: CreateTripInput = { name: form.name.trim() };
  if (form.countryId) request.countryId = Number(form.countryId);
  if (form.countryId && form.cityId) request.cityId = Number(form.cityId);
  if (form.startDate) request.startDate = form.startDate;
  if (form.endDate) request.endDate = form.endDate;
  return request;
}

// The fields shared by "New trip" and "Edit trip". The destination is picked from the country and
// city lists in the database, never typed, so every trip stores the same standard names.
export function TripDetailsForm({
  initial = emptyTripForm,
  legacyDestination,
  intro,
  submitLabel,
  pendingLabel,
  pending,
  onSubmit,
}: {
  initial?: TripFormValues;
  // An older trip may carry a free-text destination from before the lists existed.
  legacyDestination?: string | null;
  intro: string;
  submitLabel: string;
  pendingLabel: string;
  pending: boolean;
  // Call `fail` with the error if saving does not work; the form then shows what to fix.
  onSubmit: (request: CreateTripInput, fail: (error: unknown) => void) => void;
}) {
  const [form, setForm] = useState(initial);
  const [fieldErrors, setFieldErrors] = useState<TripFieldErrors>({});
  const [formError, setFormError] = useState<string | null>(null);

  const countries = useCountries();
  const selectedCountryId = form.countryId ? Number(form.countryId) : null;
  const cities = useCities(selectedCountryId);

  const update = (field: keyof TripFormValues) => (value: string) => {
    setForm((current) => ({ ...current, [field]: value }));
    setFieldErrors((current) => ({ ...current, [field]: undefined }));
  };

  function chooseCountry(value: string) {
    // A city belongs to one country, so changing the country clears the city.
    setForm((current) => ({ ...current, countryId: value, cityId: "" }));
    setFieldErrors((current) => ({ ...current, countryId: undefined, cityId: undefined }));
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const errors = validate(form);
    setFieldErrors(errors);
    setFormError(null);
    if (Object.keys(errors).length > 0) return;

    onSubmit(toRequest(form), (error) => {
      // Keep everything the user typed so they can fix it and retry (FR-022).
      const { message, fieldErrors: serverErrors } = describeTripError(error);
      setFieldErrors(serverErrors);
      setFormError(message);
    });
  }

  const countryPlaceholder = countries.isPending
    ? "Loading countries…"
    : countries.isError
      ? "Countries aren't available right now"
      : "Choose a country";

  let cityPlaceholder = "Choose a country first";
  let cityHint: string | undefined;
  let cityDisabled = true;
  if (selectedCountryId !== null) {
    if (cities.isPending) cityPlaceholder = "Loading cities…";
    else if (cities.isError) {
      cityPlaceholder = "Cities aren't available right now";
      cityHint = "You can save with just the country.";
    } else if ((cities.data ?? []).length === 0) {
      cityPlaceholder = "No cities listed for this country";
    } else {
      cityPlaceholder = "Choose a city";
      cityDisabled = false;
    }
  }

  return (
    <form noValidate onSubmit={handleSubmit} className="flex flex-col gap-4">
      <p className="text-muted-foreground">{intro}</p>

      {formError && (
        <p role="alert" className={noticeClass("danger", "font-semibold")}>
          {formError}
        </p>
      )}

      <TextField
        label="Trip name"
        icon="pin"
        required
        autoComplete="off"
        placeholder="Lisbon for Mom's 60th"
        maxLength={NAME_MAX}
        value={form.name}
        onChange={(e) => update("name")(e.target.value)}
        error={fieldErrors.name}
      />

      <SelectField
        label="Country"
        value={form.countryId}
        disabled={countries.isPending || countries.isError}
        onChange={(e) => chooseCountry(e.target.value)}
        error={fieldErrors.countryId}
        hint={
          countries.isError
            ? "You can still save the trip and add a destination later."
            : legacyDestination && !form.countryId
              ? `Current destination: ${legacyDestination}. Pick a country to replace it.`
              : undefined
        }
      >
        <option value="">{countryPlaceholder}</option>
        {(countries.data ?? []).map((country) => (
          <option key={country.id} value={String(country.id)}>
            {country.name}
          </option>
        ))}
      </SelectField>

      <SelectField
        label="City"
        value={form.cityId}
        disabled={cityDisabled}
        onChange={(e) => update("cityId")(e.target.value)}
        error={fieldErrors.cityId}
        hint={cityHint}
      >
        <option value="">{cityPlaceholder}</option>
        {selectedCountryId !== null &&
          (cities.data ?? []).map((city) => (
            <option key={city.id} value={String(city.id)}>
              {city.name}
            </option>
          ))}
      </SelectField>

      <div className="grid grid-cols-2 gap-3">
        <TextField
          label="Start date"
          type="date"
          value={form.startDate}
          onChange={(e) => update("startDate")(e.target.value)}
          error={fieldErrors.startDate}
        />
        <TextField
          label="End date"
          type="date"
          min={form.startDate || undefined}
          value={form.endDate}
          onChange={(e) => update("endDate")(e.target.value)}
          error={fieldErrors.endDate}
        />
      </div>

      <Button
        type="submit"
        disabled={pending}
        className="mt-1 min-h-12 w-full text-base"
      >
        {pending ? pendingLabel : submitLabel}
      </Button>
    </form>
  );
}
