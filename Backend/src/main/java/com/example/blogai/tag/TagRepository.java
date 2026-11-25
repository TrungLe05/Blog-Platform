package com.example.blogai.tag;

import com.example.blogai.tag.entity.Tag;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Repository
public interface TagRepository extends JpaRepository<Tag, String> {
    Set<Tag> findAllByTagIn(Set<String> tags);
    List<Tag> findAllByGroupName(String groupName);

}
