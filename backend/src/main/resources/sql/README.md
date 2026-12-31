# Database Auto-Initialization Setup

## How It Works

When you run `docker-compose up` for the **first time**, MySQL automatically executes all `.sql` files in this folder in **alphabetical order**. `docker-compose.yml` mounts this folder (`backend/src/main/resources/sql`) as `/docker-entrypoint-initdb.d` in the `db` container.

The backend does **not** run these scripts when it starts (`spring.sql.init.mode=never`). `01-cms_create.sql` begins with `DROP DATABASE`, so running it on every start would wipe all data.

### Execution Order:
1. `00-init.sql` - Info file (documentation)
2. `01-cms_create.sql` - Creates all database tables
3. `02-cms_data.sql` - Inserts sample data (users, conferences, papers, etc.)
4. `03-insert_test_users.sql` - Adds additional test users
5. `04-add_conference_id_to_paper.sql` - Schema updates/migrations
6. `05-reviewer_applications.sql` - Reviewer application table

## Fresh Start Instructions

If you want to reset the database and reload all data:

```bash
# Stop and remove containers + volumes
docker-compose down -v

# Start fresh (this will auto-run all SQL files)
docker-compose up -d
```

Without Docker (for example a local MySQL), create and seed the database by running the files above in order with the `mysql` client, or start the backend **once** with `SPRING_SQL_INIT_MODE=always`. That wipes `cmsdb` and reloads the seed data; start it normally afterwards so your data is kept.

## Important Notes

- **SQL files are ONLY executed on first container creation**
- If the database volume already exists, SQL files are ignored
- Use `-v` flag with `docker-compose down` to delete the volume
- All team members get the same data when they first run the project

## For Team Members

1. Clone the repository
2. Stay in the repository root (where `docker-compose.yml` is)
3. Run: `docker-compose up -d`
4. Database will be automatically created with all data
5. No manual SQL execution needed!

## Checking If It Worked

```bash
# Connect to database
docker-compose exec db sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" cmsdb'

# Check tables
SHOW TABLES;

# Check sample data
SELECT * FROM user;
SELECT * FROM conference;
```

## Adding New Data

To add permanent data that all team members get:
1. Add SQL statements to `02-cms_data.sql` or create a new numbered file
2. Commit and push to GitHub
3. Team members must run `docker-compose down -v` then `docker-compose up -d` to get the new data
