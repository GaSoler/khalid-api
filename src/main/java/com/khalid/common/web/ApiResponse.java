package com.khalid.common.web;

import java.util.List;

public record ApiResponse<T>(T data, List<String> errors) {

    public static <T> ApiResponse<T> of(T data) {
        return new ApiResponse<>(data, List.of());
    }
}
