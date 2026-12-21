"use client";

import { Modal } from "@/components/ui/Modal";
import { TripDetailsForm, type TripFormValues } from "./TripDetailsForm";
import { useUpdateTrip, type Trip } from "./useTrips";

function valuesFrom(trip: Trip): TripFormValues {
  return {
    name: trip.name,
    countryId: trip.countryId ? String(trip.countryId) : "",
    cityId: trip.cityId ? String(trip.cityId) : "",
    startDate: trip.startDate ?? "",
    endDate: trip.endDate ?? "",
  };
}

// The organizer changes the trip's name, destination and dates (FR: edit trip details).
export function EditTripModal({
  trip,
  open,
  onClose,
}: {
  trip: Trip;
  open: boolean;
  onClose: () => void;
}) {
  const updateTrip = useUpdateTrip(trip.id);

  function close() {
    if (updateTrip.isPending) return;
    onClose();
  }

  return (
    <Modal open={open} onClose={close} title="Edit trip">
      {/* Mounted only while open, so it always starts from the trip's saved details. */}
      {open && (
        <TripDetailsForm
          initial={valuesFrom(trip)}
          legacyDestination={trip.countryId ? null : trip.destination}
          intro="Change anything you like. The new details show for everyone on the trip."
          submitLabel="Save changes"
          pendingLabel="Saving…"
          pending={updateTrip.isPending}
          onSubmit={(request, fail) =>
            updateTrip.mutate(request, { onSuccess: () => onClose(), onError: fail })
          }
        />
      )}
    </Modal>
  );
}
