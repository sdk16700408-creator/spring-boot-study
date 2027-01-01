package com.kh.wineparty.comment.controller;
import com.kh.wineparty.auth.model.vo.CustomUserDetails;
import com.kh.wineparty.comment.model.dto.*;
import com.kh.wineparty.comment.model.service.CommentService;
import com.kh.wineparty.common.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api") @RequiredArgsConstructor
public class CommentController {
    private final CommentService commentService;
    @PostMapping("/posts/{postNo}/comments")
    public ResponseEntity<Void> save(@PathVariable("postNo") Long postNo,@Valid @RequestBody CommentRequestDto dto,
                                     @AuthenticationPrincipal CustomUserDetails user) {
        commentService.save(postNo,user.getMemberNo(),dto);
        return ResponseEntity.status(201).build();
    }
    @GetMapping("/posts/{postNo}/comments")
    public ApiResponse<CommentListResponseDto> findByPostNo(@PathVariable("postNo") Long postNo,
                               @AuthenticationPrincipal CustomUserDetails user) {
        return ApiResponse.ok(commentService.findByPostNo(postNo,user == null ? null : user.getMemberNo()));
    }
    @PutMapping("/comments/{commentNo}")
    public ResponseEntity<Void> update(@PathVariable("commentNo") Long commentNo,@Valid @RequestBody CommentRequestDto dto,
                                       @AuthenticationPrincipal CustomUserDetails user) {
        commentService.update(commentNo,user.getMemberNo(),dto);
        return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/comments/{commentNo}")
    public ResponseEntity<Void> delete(@PathVariable("commentNo") Long commentNo,
                                       @AuthenticationPrincipal CustomUserDetails user) {
        commentService.delete(commentNo,user.getMemberNo());
        return ResponseEntity.noContent().build();
    }
}
