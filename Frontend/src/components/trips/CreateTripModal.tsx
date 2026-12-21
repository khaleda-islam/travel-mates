"use client";

import { useRouter } from "next/navigation";
import { Modal } from "@/components/ui/Modal";
import { TripDetailsForm } from "./TripDetailsForm";
import { useCreateTrip } from "./useTrips";

export function CreateTripModal({
  open,
  onClose,
}: {
  open: boolean;
  onClose: () => void;
}) {
  const router = useRouter();
  const createTrip = useCreateTrip();

  function close() {
    if (createTrip.isPending) return;
    onClose();
  }

  return (
    <Modal open={open} onClose={close} title="New trip">
      {/* The form only exists while the dialog is open, so it starts empty every time. */}
      {open && (
        <TripDetailsForm
          intro="Only the name is needed. You can add the rest later."
          submitLabel="Create trip"
          pendingLabel="Creating trip…"
          pending={createTrip.isPending}
          onSubmit={(request, fail) =>
            createTrip.mutate(request, {
              onSuccess: (trip) => {
                onClose();
                router.push(`/trips/${trip.id}`);
              },
              onError: fail,
            })
          }
        />
      )}
    </Modal>
  );
}
