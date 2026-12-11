package com.vinsguru.netflux.movie.repository;

import com.vinsguru.netflux.movie.entity.Movie;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MovieRepository extends JpaRepository<Movie, Long>, JpaSpecificationExecutor<Movie> {

    // Specification/JPQL cannot express a ranked genre-intersection count across a
    // text[] column; native SQL is required per the ranking-query exception. The
    // target movie's genres are looked up inside the query itself (via a CTE), so
    // the caller only needs to pass id and limit.
    @Query(value = """
            WITH target AS (SELECT genres FROM movie WHERE id = :id)
            SELECT m.*
            FROM movie m, target t
            WHERE m.id <> :id
              AND m.genres && t.genres
            ORDER BY cardinality(ARRAY(SELECT UNNEST(m.genres) INTERSECT SELECT UNNEST(t.genres))) DESC,
                     m.vote_count DESC,
                     m.id ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Movie> findSimilarMovies(@Param("id") Long id, @Param("limit") int limit);

}
