package com.movie.dto;

import lombok.Data;

@Data
public class MovieReviewRequest {
    /** 1–10 分，可选 */
    private Integer rating;
    private String comment;
}
