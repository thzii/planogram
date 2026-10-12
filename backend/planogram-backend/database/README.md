# Database scripts

`schema.sql` is the canonical MariaDB schema for a clean RetailVision database.
It implements the current organization, store, user, catalog, planogram, image,
embedding, session, and organization-registration model.

Run it only against an empty database. The historical root-level SQL dump uses
an older ownership model and contains seed data. Moving that data to this schema
requires a reviewed migration, especially for these breaking changes:

- stores now belong directly to one organization;
- brands and categories are global catalogs;
- subcategories and competitor-product tables are no longer in the schema;
- product media is normalized into `product_image` and
  `product_image_embedding`;
- refresh tokens are stored as hashes in `user_session` instead of on `user`.

The scripts under `migrations/` remain manual and are not run by the application.
