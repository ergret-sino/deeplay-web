# Plant Encyclopedia

English | [简体中文](README.md)

A plant information system built with JSP, Servlet and JDBC. Beyond ordinary CRUD, it lets you search, create and delete records with a plain sentence: the description is turned into a structured profile by an LLM, then matched against stored vectors by cosine similarity.

## Features

- **Accounts**: registration and login, session-based state, a servlet filter guards the protected pages.
- **Plant management**: create, edit, delete and view. Chinese and Latin names are checked for duplicates, Latin names are validated, and all seven taxonomic ranks are required.
- **Search and browse**: keyword search across Chinese name, Latin name, aliases, family and genus; optional taxonomy filter; a six-level taxonomic tree (kingdom to genus).
- **Images**: uploads are renamed after the Latin name, converted to JPG and overwritten in place, so each plant keeps exactly one photo.
- **AI helpers**: natural-language search, profile generation for new records, and record lookup before deletion. Nothing is written until the user confirms.

## Stack

| Layer | Choice |
|---|---|
| Front end | JSP, vanilla JS, jQuery (Ajax) |
| API | Servlet 3.1 (`javax.servlet`) |
| Business | Plain Java services over JDBC |
| Database | SQL Server (`mssql-jdbc`) |
| LLM | DeepSeek `deepseek-chat` for extraction |
| Embeddings | SiliconFlow `BAAI/bge-m3` (1024-dim) |

## Getting started

### Requirements

- JDK 8 or later
- **Tomcat 8.5 or 9** — the project uses `javax.servlet`; Tomcat 10+ moved to `jakarta.servlet` and will not compile as-is
- SQL Server 2019 or later, or Express
- Network access to `api.deepseek.com` and `api.siliconflow.cn`

### 1. Create the database

Run `sql/plant_db.sql` in SSMS. It creates the `PlantDB` database, the `dbo.plant` table and the `dbo.[user]` table.

### 2. Configure the connection

All connection settings live in `src/db.properties` — no Java edits needed:

```properties
db.host=localhost
db.port=1433
db.name=PlantDB
db.user=sa
db.password=123456
db.params=encrypt=false;
```

If you run a default instance with the `sa` account, only `db.password` needs changing. Environment variables of the same meaning (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `DB_PARAMS`) take precedence, which is handy for deployment.

**On the first request the app creates the database, tables and indexes automatically**, so you do not have to run the script beforehand. If the account lacks `CREATE DATABASE` rights, run `sql/plant_db.sql` once in SSMS instead.

Remember to copy `src/db.properties` into `web/WEB-INF/classes/` when compiling — it is loaded from the classpath.

### 3. Provide two API keys

In `src/util/ApiUtil.java`:

```java
// DeepSeek chat key: https://platform.deepseek.com
private static final String DEEPSEEK_KEY = "";

// Embedding key: https://cloud.siliconflow.cn (bge-m3 has a free tier)
private static final String EMBED_KEY = "";
```

You can also set `DEEPSEEK_API_KEY` and `SILICONFLOW_API_KEY` as environment variables; the constants are only used when they are non-empty. **Prefer environment variables for any public deployment.**

### 4. Compile and deploy

```bash
javac -encoding UTF-8 \
  -cp "web/WEB-INF/lib/servlet-api.jar:web/WEB-INF/lib/mssql-jdbc-13.6.0.jre8.jar" \
  -d web/WEB-INF/classes $(find src -name "*.java")
```

On Windows, separate classpath entries with `;`. Deploy the `web` directory to Tomcat and open `http://localhost:8080/<context-path>/login.jsp`.

You can insert an account directly into `dbo.[user]` or use the registration page.

## How the AI features work

1. The user types a sentence, for example *"the greyish, coral-like lichen that grows on cold alpine ground"*.
2. DeepSeek converts it into a JSON profile: names, aliases, seven taxonomic ranks, distribution and habit. This step only extracts information.
3. The profile is rendered into a fixed-format text block and embedded into a 1024-dimensional vector by bge-m3.
4. Cosine similarity is computed against the `full_vec` column of every row. Candidates are first narrowed by taxonomic level, then the top three are returned.
5. Creating or editing a record regenerates its vector, so new data is searchable immediately.

The model never touches the database: it only returns JSON, while validation, ranking, filtering and persistence stay in Java.

## Layout

```
src/
  servlet/   endpoints: auth, plant CRUD, taxonomy, image upload, AI entry
  service/   PlantService: all reads and writes for the plant table
  filter/    LoginFilter: blocks unauthenticated access
  util/      DB connection, AI clients, JSON, image storage, input validation
  db.properties  connection settings, copied into classes at compile time
web/
  *.jsp      pages
  js/        shared scripts
  WEB-INF/   web.xml, lib, classes
sql/         schema script
```

## Known limitations

- Passwords are stored in plain text. This is fine for teaching and demos only; use a salted hash (BCrypt, Argon2) in production.
- The vector dimension is fixed at 1024. Any replacement embedding model must match, or cosine similarity becomes meaningless.
- If you reuse `full_vec` values produced elsewhere, regenerate them with the current model so both sides share the same vector space.

## About sample data and images

The repository ships the schema only — no plant records, no photos. `web/image/` is an empty directory where uploaded files are stored by Latin name; deleting a record does not delete its file.

A fresh database is empty. Add one plant through the "new plant" form and search, taxonomy and AI Q&A are ready to try.

## License

The source code is released under the [MIT](LICENSE) license.

## Contributing

Issues and pull requests are welcome. Please make sure no keys or database credentials are committed.
