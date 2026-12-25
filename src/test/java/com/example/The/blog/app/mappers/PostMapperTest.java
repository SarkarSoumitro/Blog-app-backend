package com.example.The.blog.app.mappers;

import com.example.The.blog.app.domain.CreatePostRequest;
import com.example.The.blog.app.domain.dtos.CreatePostDtos;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PostMapperTest {

    private final PostMapper postMapper = Mappers.getMapper(PostMapper.class);

    @Test
    void mapsTagIdsWhenCreatingPost() {
        Set<UUID> tagIds = Set.of(UUID.randomUUID(), UUID.randomUUID());
        CreatePostDtos request = CreatePostDtos.builder()
                .tagId(tagIds)
                .build();

        CreatePostRequest mappedRequest = postMapper.tocreatePostRequest(request);

        assertEquals(tagIds, mappedRequest.getTagIds());
    }
}
