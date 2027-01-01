package com.kh.wineparty.common.response;
import lombok.AllArgsConstructor;
import lombok.Getter;
@Getter @AllArgsConstructor
public class ApiResponse<T> {
    private final int code;
    private final String msg;
    private final T data;
    public static <T> ApiResponse<T> ok(T data) { return new ApiResponse<>(200, "조회 성공", data); }
}
