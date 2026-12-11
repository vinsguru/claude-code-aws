# Releasing a Change

Change the similar movies in movie-service, and let the pipeline release it.

## Before You Start

* Netflux is running on AWS.
* Open `Skyfall` on the site, and note the **Similar Movies** row.

## 1. Change the Query

The similar movies use only the genres today. This change adds the themes too.

* In the `netflux-app` folder, create a new branch from an up-to-date `main`:

```
git checkout main
git pull
git checkout -b feature/similar-movies-themes
```

* Open `movie-service/src/main/java/com/vinsguru/netflux/movie/repository/MovieRepository.java`.
* Replace the query in `findSimilarMovies` with this one:

```sql
WITH target AS (SELECT genres, themes FROM movie WHERE id = :id)
SELECT m.*
FROM movie m, target t
WHERE m.id <> :id
  AND (m.genres && t.genres OR m.themes && t.themes)
ORDER BY 2 * cardinality(ARRAY(SELECT UNNEST(m.themes) INTERSECT SELECT UNNEST(t.themes)))
           + cardinality(ARRAY(SELECT UNNEST(m.genres) INTERSECT SELECT UNNEST(t.genres))) DESC,
         m.vote_count DESC,
         m.id ASC
LIMIT :limit
```

* Run the tests:

```
cd movie-service
mvn test
cd ..
```

You should see all tests pass.

## 2. Release the Change

* Commit and push the change:

```
git add movie-service/src/main/java/com/vinsguru/netflux/movie/repository/MovieRepository.java
git commit -m "feat: include themes in similar movies"
git push -u origin feature/similar-movies-themes
```

* Open the PR:

```
gh pr create --base main --title "feat: include themes in similar movies" --body "Rank similar movies by shared themes and genres."
```

* Merge the PR on GitHub.
* In **Actions**, you should see only the `release-movie-service` run.

## 3. Check the Site

* When the run is done, open `Skyfall` again.

You should see mostly James Bond movies in the **Similar Movies** row.

Try these too:

* `Harry Potter and the Philosopher's Stone`
* `The Matrix`
* `The Hunger Games`
* `The Godfather`
