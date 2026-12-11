package com.vinsguru.netflux.movie;

import com.vinsguru.netflux.movie.dto.MovieSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.ProblemDetail;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@AutoConfigureRestTestClient
class MovieSimilarApiTest {

    @Autowired
    RestTestClient restTestClient;

    @Test
    @DisplayName("Should return movies sharing at least one genre, ordered by match count desc then vote count desc")
    @Sql(scripts = "/sql/insert-movies-similar.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
    @Sql(scripts = "/sql/delete-movies-similar.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
    void shouldReturnSimilarMoviesOrderedByMatchCountThenVoteCount() {
        var results = fetchSimilar(101, "");

        assertThat(results).extracting(MovieSummary::id)
                .containsExactly(102L, 103L, 104L, 107L, 108L);
    }

    @Test
    @DisplayName("Should exclude the given movie's own id from the results")
    @Sql(scripts = "/sql/insert-movies-similar.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
    @Sql(scripts = "/sql/delete-movies-similar.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
    void shouldExcludeGivenMovieFromResults() {
        var results = fetchSimilar(101, "");

        assertThat(results).extracting(MovieSummary::id)
                .doesNotContain(101L);
    }

    @Test
    @DisplayName("Should return an empty list when the movie has no genres")
    @Sql(scripts = "/sql/insert-movies-similar.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
    @Sql(scripts = "/sql/delete-movies-similar.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
    void shouldReturnEmptyListWhenMovieHasNoGenres() {
        var results = fetchSimilar(106, "");

        assertThat(results).isEmpty();
    }

    @Test
    @DisplayName("Should return an empty list when no other movie shares a genre")
    @Sql(scripts = "/sql/insert-movies-similar.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
    @Sql(scripts = "/sql/delete-movies-similar.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
    void shouldReturnEmptyListWhenNoSharedGenre() {
        var results = fetchSimilar(105, "");

        assertThat(results).isEmpty();
    }

    @Test
    @DisplayName("Should rank match count above vote count")
    @Sql(scripts = "/sql/insert-movies-similar.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
    @Sql(scripts = "/sql/delete-movies-similar.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
    void shouldRankMatchCountAboveVoteCount() {
        var results = fetchSimilar(101, "");

        // movie 102 has 2 matching genres; movie 103 has only 1 match despite a much
        // higher vote count, so 102 must still rank ahead of 103.
        assertThat(results).extracting(MovieSummary::id)
                .containsSubsequence(102L, 103L);
    }

    @Test
    @DisplayName("Should break a full tie (same match count, same vote count) by ascending id")
    @Sql(scripts = "/sql/insert-movies-similar.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
    @Sql(scripts = "/sql/delete-movies-similar.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
    void shouldBreakFullTieByAscendingId() {
        var results = fetchSimilar(101, "");

        // movies 107 and 108 tie on both match count and vote count.
        assertThat(results).extracting(MovieSummary::id)
                .containsSubsequence(107L, 108L);
    }

    @Test
    @DisplayName("Should truncate results when an explicit limit param is given")
    @Sql(scripts = "/sql/insert-movies-similar.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
    @Sql(scripts = "/sql/delete-movies-similar.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
    void shouldTruncateResultsWithExplicitLimit() {
        var results = fetchSimilar(101, "?limit=2");

        assertThat(results).extracting(MovieSummary::id)
                .containsExactly(102L, 103L);
    }

    @Test
    @DisplayName("Should silently clamp a limit below the minimum to 1")
    @Sql(scripts = "/sql/insert-movies-similar.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
    @Sql(scripts = "/sql/delete-movies-similar.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
    void shouldClampLimitBelowMinimum() {
        var results = fetchSimilar(101, "?limit=0");

        assertThat(results).extracting(MovieSummary::id)
                .containsExactly(102L);
    }

    @Test
    @DisplayName("Should silently clamp a limit above the maximum to 20")
    @Sql(scripts = "/sql/insert-movies-similar.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
    @Sql(scripts = "/sql/delete-movies-similar.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
    void shouldClampLimitAboveMaximum() {
        var results = fetchSimilar(101, "?limit=500");

        assertThat(results).extracting(MovieSummary::id)
                .containsExactly(102L, 103L, 104L, 107L, 108L);
    }

    @Test
    @DisplayName("Should return 404 ProblemDetail when the movie does not exist")
    void shouldReturn404WhenMovieNotFound() {
        var problem = restTestClient.get()
                .uri("/api/movies/{id}/similar", 999)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody(ProblemDetail.class)
                .returnResult()
                .getResponseBody();

        assertThat(problem.getStatus()).isEqualTo(404);
        assertThat(problem.getTitle()).isEqualTo("Movie Not Found");
    }

    @Test
    @DisplayName("Should return 400 ProblemDetail when limit is non-numeric")
    void shouldReturn400WhenLimitIsNonNumeric() {
        var problem = restTestClient.get()
                .uri("/api/movies/{id}/similar?limit=abc", 101)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody(ProblemDetail.class)
                .returnResult()
                .getResponseBody();

        assertThat(problem.getStatus()).isEqualTo(400);
    }

    private List<MovieSummary> fetchSimilar(long id, String queryString) {
        return restTestClient.get()
                .uri("/api/movies/" + id + "/similar" + queryString)
                .exchange()
                .expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<List<MovieSummary>>() {})
                .returnResult()
                .getResponseBody();
    }

}
