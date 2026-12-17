package com.blogapp.services;

import org.springframework.web.multipart.MultipartFile;
import java.io.*;

public interface FileService {
    String store(MultipartFile image);
    void removeAfterCommit(String name);
    InputStream getResource(String name) throws IOException;
}
