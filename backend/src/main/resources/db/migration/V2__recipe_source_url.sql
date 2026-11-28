-- Web page a recipe originally comes from, independent of the file it was imported from.
ALTER TABLE recipe ADD COLUMN source_url VARCHAR(1000);

UPDATE recipe SET source_url = source_ref
WHERE source_type = 'URL' AND (source_ref LIKE 'http://%' OR source_ref LIKE 'https://%');
