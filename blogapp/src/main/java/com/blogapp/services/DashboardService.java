package com.blogapp.services;

import com.blogapp.repositories.PostRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class DashboardService {

    @Autowired
    private PostRepo postRepository;

    public Map<String, Object> getDashboardStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalPosts", postRepository.countAllPosts());
        stats.put("postsPerCategory", postRepository.countPostsPerCategory());
        stats.put("postsByAuthor", postRepository.postCountByAuthor());
        return stats;
    }
}

