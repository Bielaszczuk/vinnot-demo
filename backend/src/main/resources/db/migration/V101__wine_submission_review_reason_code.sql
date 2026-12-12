-- #556 QM5-9: a moderator's decision reason becomes a preset code that clients translate, instead of the label text
-- stored in the moderator's UI language. review_reason keeps its text everywhere (apps that only read the text keep
-- showing it); new preset decisions store the code and no text, and the API fills the text in the reader's language.
ALTER TABLE wine_submissions ADD COLUMN review_reason_code varchar(40);
ALTER TABLE wine_submissions ADD CONSTRAINT chk_wine_submissions_review_reason_code CHECK (
    review_reason_code IS NULL OR review_reason_code IN (
        'VERIFIED_LABEL', 'NEW_TO_CATALOG', 'ALREADY_IN_CATALOG', 'SAME_WINE_OTHER_NAME', 'NOT_A_WINE',
        'DUPLICATE_SUBMISSION', 'INAPPROPRIATE', 'LABEL_UNREADABLE', 'MISSING_DETAILS', 'WRONG_DETAILS', 'OTHER'));

-- The website and the app sent each preset as its es or en label. A label converts only on a moderator's decision
-- (reviewed_by set) whose status is the one that preset explains, ignoring case and surrounding spaces. Only the code is
-- set; updated_at stays, so no notice is queued again.
UPDATE wine_submissions SET review_reason_code = CASE lower(trim(review_reason))
        WHEN 'datos verificados con la etiqueta' THEN 'VERIFIED_LABEL'
        WHEN 'details verified against the label' THEN 'VERIFIED_LABEL'
        WHEN 'vino nuevo para el catálogo' THEN 'NEW_TO_CATALOG'
        WHEN 'new wine for the catalog' THEN 'NEW_TO_CATALOG'
    END
WHERE reviewed_by IS NOT NULL AND status = 'APPROVED' AND lower(trim(review_reason)) IN (
    'datos verificados con la etiqueta', 'details verified against the label',
    'vino nuevo para el catálogo', 'new wine for the catalog');

UPDATE wine_submissions SET review_reason_code = CASE lower(trim(review_reason))
        WHEN 'el vino ya está en el catálogo' THEN 'ALREADY_IN_CATALOG'
        WHEN 'this wine is already in the catalog' THEN 'ALREADY_IN_CATALOG'
        WHEN 'es el mismo vino con otro nombre' THEN 'SAME_WINE_OTHER_NAME'
        WHEN 'same wine under a different name' THEN 'SAME_WINE_OTHER_NAME'
    END
WHERE reviewed_by IS NOT NULL AND status = 'DUPLICATE' AND lower(trim(review_reason)) IN (
    'el vino ya está en el catálogo', 'this wine is already in the catalog',
    'es el mismo vino con otro nombre', 'same wine under a different name');

UPDATE wine_submissions SET review_reason_code = CASE lower(trim(review_reason))
        WHEN 'la foto no corresponde a un vino' THEN 'NOT_A_WINE'
        WHEN 'the photo is not of a wine' THEN 'NOT_A_WINE'
        WHEN 'esta propuesta ya fue enviada' THEN 'DUPLICATE_SUBMISSION'
        WHEN 'this submission was already sent' THEN 'DUPLICATE_SUBMISSION'
        WHEN 'contenido inapropiado' THEN 'INAPPROPRIATE'
        WHEN 'inappropriate content' THEN 'INAPPROPRIATE'
    END
WHERE reviewed_by IS NOT NULL AND status = 'REJECTED' AND lower(trim(review_reason)) IN (
    'la foto no corresponde a un vino', 'the photo is not of a wine',
    'esta propuesta ya fue enviada', 'this submission was already sent',
    'contenido inapropiado', 'inappropriate content');

UPDATE wine_submissions SET review_reason_code = CASE lower(trim(review_reason))
        WHEN 'la foto de la etiqueta no se lee bien' THEN 'LABEL_UNREADABLE'
        WHEN 'the label photo is hard to read' THEN 'LABEL_UNREADABLE'
        WHEN 'faltan datos del vino' THEN 'MISSING_DETAILS'
        WHEN 'some wine details are missing' THEN 'MISSING_DETAILS'
        WHEN 'algunos datos no coinciden con la etiqueta' THEN 'WRONG_DETAILS'
        WHEN 'some details do not match the label' THEN 'WRONG_DETAILS'
    END
WHERE reviewed_by IS NOT NULL AND status = 'CHANGES_REQUESTED' AND lower(trim(review_reason)) IN (
    'la foto de la etiqueta no se lee bien', 'the label photo is hard to read',
    'faltan datos del vino', 'some wine details are missing',
    'algunos datos no coinciden con la etiqueta', 'some details do not match the label');
