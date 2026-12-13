-- URL ảnh thực tế (CDN, signed URL) thường dài hơn 200/500 ký tự -> nới rộng cột.
ALTER TABLE menu_items ALTER COLUMN image TYPE VARCHAR(2048);
ALTER TABLE categories ALTER COLUMN image TYPE VARCHAR(2048);
