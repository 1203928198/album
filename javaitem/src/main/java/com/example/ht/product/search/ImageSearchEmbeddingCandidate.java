package com.example.ht.product.search;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A canonical vector candidate returned by the Python service. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImageSearchEmbeddingCandidate {
    private Long embeddingId;
    private Double score;
    private Double rawScore;
}
