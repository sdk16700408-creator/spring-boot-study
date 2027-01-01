package com.kh.wineparty.post.model.service;
import com.kh.wineparty.exception.ApiException;
import com.kh.wineparty.post.model.vo.Post;
import com.kh.wineparty.post.model.dto.PostResponseDto;
import com.kh.wineparty.post.model.dao.PostMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.util.List;
@Service @RequiredArgsConstructor
public class PostService {
    private final PostMapper postMapper;
    public List<PostResponseDto> findAll() {
        return postMapper.findAll().stream().map(PostResponseDto::from).toList();
    }
    public PostResponseDto findByPostNo(Long postNo) { return PostResponseDto.from(requirePost(postNo)); }
    public Post requirePost(Long postNo) {
        return postMapper.findByPostNo(postNo)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,"모임 공지를 찾을 수 없습니다."));
    }
}
