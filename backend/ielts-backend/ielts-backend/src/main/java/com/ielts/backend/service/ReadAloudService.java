package com.ielts.backend.service;

import com.ielts.backend.dto.response.ReadAloudResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public interface ReadAloudService {

    /** Scores one recorded read-aloud sentence ({@code item}) of a pronunciation drill. Nothing is stored. */
    ReadAloudResponse score(UUID exerciseId, String item, MultipartFile audio);
}
