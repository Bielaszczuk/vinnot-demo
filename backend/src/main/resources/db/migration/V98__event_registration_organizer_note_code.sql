-- Organizer notes become reason codes that clients translate, instead of display text stored in the language of
-- whoever wrote it. organizer_note keeps the free text ("Other" reasons, approval notes) and the legacy text of rows
-- this migration cannot convert safely.
ALTER TABLE event_registrations ADD COLUMN organizer_note_code varchar(40);
ALTER TABLE event_registrations ADD CONSTRAINT chk_event_registrations_organizer_note_code CHECK (
    organizer_note_code IS NULL OR organizer_note_code IN (
        'EVENT_FULL', 'REQUIREMENTS_NOT_MET', 'DUPLICATE_REGISTRATION', 'CONFIRMING_AVAILABILITY',
        'GROUP_EXCEEDS_CAPACITY'));

-- Only these columns change: status, payment_status and notification_version stay, so no notice is queued.
-- The automatic waitlist note was written in English by the server only, whatever happened to the row since.
UPDATE event_registrations SET organizer_note_code = 'GROUP_EXCEEDS_CAPACITY', organizer_note = NULL
WHERE organizer_note = 'The requested group exceeds currently available capacity';

-- Preset reasons were stored in the organizer's language (es or en). EVENT_FULL has a different text for each
-- action, so a text converts only while the status still says which action wrote it.
UPDATE event_registrations SET organizer_note_code = CASE organizer_note
        WHEN 'No quedan lugares disponibles' THEN 'EVENT_FULL'
        WHEN 'No spots are left' THEN 'EVENT_FULL'
        WHEN 'La inscripción no cumple los requisitos del evento' THEN 'REQUIREMENTS_NOT_MET'
        WHEN 'The registration does not meet the event requirements' THEN 'REQUIREMENTS_NOT_MET'
        WHEN 'Ya existe otra inscripción con estos datos' THEN 'DUPLICATE_REGISTRATION'
        WHEN 'Another registration with these details already exists' THEN 'DUPLICATE_REGISTRATION'
    END, organizer_note = NULL
WHERE status = 'REJECTED' AND organizer_note IN (
    'No quedan lugares disponibles', 'No spots are left',
    'La inscripción no cumple los requisitos del evento', 'The registration does not meet the event requirements',
    'Ya existe otra inscripción con estos datos', 'Another registration with these details already exists');

UPDATE event_registrations SET organizer_note_code = CASE organizer_note
        WHEN 'El cupo está completo por ahora' THEN 'EVENT_FULL'
        WHEN 'The event is full for now' THEN 'EVENT_FULL'
        WHEN 'Estamos confirmando la disponibilidad' THEN 'CONFIRMING_AVAILABILITY'
        WHEN 'We are confirming availability' THEN 'CONFIRMING_AVAILABILITY'
    END, organizer_note = NULL
WHERE status = 'WAITLISTED' AND organizer_note IN (
    'El cupo está completo por ahora', 'The event is full for now',
    'Estamos confirmando la disponibilidad', 'We are confirming availability');
