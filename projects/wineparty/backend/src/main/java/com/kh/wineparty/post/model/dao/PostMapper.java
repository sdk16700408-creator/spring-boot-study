package com.kh.wineparty.post.model.dao;

import com.kh.wineparty.post.model.vo.Post;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;
import java.util.Optional;

@Mapper
public interface PostMapper {
    List<Post> findAll();
    Optional<Post> findByPostNo(@Param("postNo") Long postNo);
}
