package com.kh.wineparty.post.controller;
import com.kh.wineparty.common.response.ApiResponse;
import com.kh.wineparty.post.model.dto.PostResponseDto;
import com.kh.wineparty.post.model.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/posts") @RequiredArgsConstructor
public class PostController {
    private final PostService postService;
    @GetMapping
    public ApiResponse<List<PostResponseDto>> findAll() { return ApiResponse.ok(postService.findAll()); }
    @GetMapping("/{postNo}")
    public ApiResponse<PostResponseDto> findByPostNo(@PathVariable("postNo") Long postNo) {
        return ApiResponse.ok(postService.findByPostNo(postNo));
    }
}
