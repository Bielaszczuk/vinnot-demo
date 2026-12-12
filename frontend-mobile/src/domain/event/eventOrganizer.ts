import type { EventOrganizer } from "./event.types";

/** Whether the organizer has any detail worth showing (name, email, phone or website). */
export function hasOrganizerDetails(organizer: EventOrganizer): boolean {
  return [organizer.name, organizer.email, organizer.phone, organizer.website].some((value) => !!value?.trim());
}
