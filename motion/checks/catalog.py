"""Exercise the shipped catalog SQL against an in-memory SQLite database."""
import re
import sqlite3
from pathlib import Path

source = Path(__file__).resolve().parents[1] / "src/androidMain/kotlin/milton/Catalog.kt"
queries = re.findall(r'"((?:SELECT|INSERT|UPDATE|DELETE|CREATE) [^"]*)"', source.read_text())
db = sqlite3.connect(":memory:")
for ddl in queries:
    if ddl.startswith("CREATE "):
        db.execute(ddl)


def execute(prefix, *params):
    # A whole query, or the start of one.
    query, = [q for q in queries if q == prefix] or [q for q in queries if q.startswith(prefix)]
    return db.execute(query, params).fetchone()


book = "1.epub"
digest = "sample"
uri = "content://provider/books/one"
execute("INSERT OR REPLACE INTO library", book, "Title", "Author", digest, 123, 2, 784)
assert execute("SELECT title", book, "123") == ("Title", "Author", 2, 784)
assert execute("SELECT title", book, "122") is None
assert execute("SELECT id FROM library WHERE", digest) == (book,)
execute("INSERT OR REPLACE INTO sources", uri, "one", book)
assert execute("SELECT uri,stamp,book") == (uri, "one", book)
assert execute("SELECT id FROM library") == (book,)
execute("DELETE FROM library", book)
execute("UPDATE sources", book)
assert execute("SELECT id FROM library WHERE", digest) is None
assert execute("SELECT uri,stamp,book") == (uri, "one", "")
# A changed document replaces its own row, whatever became of the earlier version.
execute("INSERT OR REPLACE INTO sources", uri, "two", "!9")
assert execute("SELECT uri,stamp,book") == (uri, "two", "!9")
assert db.execute("SELECT count(*) FROM sources").fetchone() == (1,)
db.close()
print("Catalog metadata, digest lookup, change detection and removal tombstones passed")
