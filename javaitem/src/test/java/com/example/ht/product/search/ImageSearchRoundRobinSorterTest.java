package com.example.ht.product.search;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageSearchRoundRobinSorterTest {

    @Test
    void shouldInterleaveOneProductPerOwnerAndKeepOwnerRelevanceOrder() {
        List<Candidate> relevanceOrdered = Arrays.asList(
                candidate("self-1", 10L),
                candidate("self-2", 10L),
                candidate("follow-a-1", 20L),
                candidate("follow-b-1", 30L),
                candidate("follow-a-2", 20L),
                candidate("self-3", 10L)
        );

        List<Candidate> ordered = ImageSearchRoundRobinSorter.order(
                relevanceOrdered,
                Arrays.asList(10L, 20L, 30L),
                Candidate::getOwnerId
        );

        assertEquals(
                Arrays.asList("self-1", "follow-a-1", "follow-b-1", "self-2", "follow-a-2", "self-3"),
                ids(ordered)
        );
    }

    @Test
    void shouldRetainUnexpectedAndOwnerlessProductsWithoutChangingTheirRelativeOrder() {
        List<Candidate> ordered = ImageSearchRoundRobinSorter.order(
                Arrays.asList(
                        candidate("follow-1", 20L),
                        candidate("unexpected-1", 99L),
                        candidate("follow-2", 20L),
                        candidate("unexpected-2", 99L),
                        candidate("ownerless", null)
                ),
                Arrays.asList(10L, 20L),
                Candidate::getOwnerId
        );

        assertEquals(
                Arrays.asList("follow-1", "unexpected-1", "follow-2", "unexpected-2", "ownerless"),
                ids(ordered)
        );
    }

    @Test
    void shouldReturnEmptyListForEmptyInput() {
        assertTrue(ImageSearchRoundRobinSorter.order(
                Collections.<Candidate>emptyList(),
                Collections.singletonList(10L),
                Candidate::getOwnerId
        ).isEmpty());
    }

    private static Candidate candidate(String id, Long ownerId) {
        return new Candidate(id, ownerId);
    }

    private static List<String> ids(List<Candidate> candidates) {
        return candidates.stream().map(Candidate::getId).collect(Collectors.toList());
    }

    private static final class Candidate {
        private final String id;
        private final Long ownerId;

        private Candidate(String id, Long ownerId) {
            this.id = id;
            this.ownerId = ownerId;
        }

        private String getId() {
            return id;
        }

        private Long getOwnerId() {
            return ownerId;
        }
    }
}
