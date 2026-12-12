-- #556 QW5-16: a rejection stores a preset reason code in review_reason and, only for OTHER, an optional detail of up
-- to 500 characters (checked by the application) in review_reason_detail. Rows rejected before keep the text the
-- reviewer typed in review_reason; the admin API shows it as OTHER with that text as the detail. Nothing is rewritten.
ALTER TABLE social_posts ADD COLUMN IF NOT EXISTS review_reason_detail TEXT;
