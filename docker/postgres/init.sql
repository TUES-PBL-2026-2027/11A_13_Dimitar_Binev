-- Runs once, when the database volume is empty.
-- Creates the database and its two users; the tables come later from Flyway.

\getenv db_name DB_NAME
\getenv owner_user DB_OWNER_USER
\getenv owner_password DB_OWNER_PASSWORD
\getenv app_user DB_APP_USER
\getenv app_password DB_APP_PASSWORD

-- Owner of the schema: used only for the migrations.
CREATE ROLE :"owner_user" LOGIN PASSWORD :'owner_password';

-- Limited user of the running application: cannot change the schema.
CREATE ROLE :"app_user" LOGIN PASSWORD :'app_password';

CREATE DATABASE :"db_name" OWNER :"owner_user";

-- By default every user may connect to every database.
REVOKE ALL ON DATABASE :"db_name" FROM PUBLIC;
GRANT CONNECT ON DATABASE :"db_name" TO :"app_user";

\connect :"db_name"

ALTER SCHEMA public OWNER TO :"owner_user";
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO :"app_user";
