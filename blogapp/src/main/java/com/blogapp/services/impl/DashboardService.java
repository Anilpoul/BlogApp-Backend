package com.blogapp.services.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import com.blogapp.repositories.PostRepo;
import org.springframework.stereotype.Service;
import java.util.HashMap;
import java.util.Map;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class DashboardService {

    private final PostRepo postRepository;

    public Map<String, Object> getDashboardStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalPosts", postRepository.countAllPosts());
        stats.put("postsPerCategory", postRepository.countPostsPerCategory());
        stats.put("postsByAuthor", postRepository.postCountByAuthor());
        return stats;
    }
}
