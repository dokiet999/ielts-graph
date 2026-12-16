package com.ielts.backend.service.implement;

import com.ielts.backend.dto.response.ReadAloudResponse;
import com.ielts.backend.entity.Exercise;
import com.ielts.backend.exception.customException.BadRequestException;
import com.ielts.backend.exception.customException.ResourceNotFoundException;
import com.ielts.backend.repository.ExerciseRepository;
import com.ielts.backend.service.ReadAloudService;
import com.ielts.backend.service.speaking.ReadAloudResult;
import com.ielts.backend.service.speaking.SpeakingAsrClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Read-aloud practice of the KG v1 pronunciation drills: the sentences are in {@code exercises.content.readAloud}
 * ({@code [{"id": "1", "text": "..."}]}). The audio goes to the ASR service with the sentence as reference text, and
 * the feedback is returned without storing anything (the audio file is deleted at once).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReadAloudServiceImpl implements ReadAloudService {

    static final long MAX_BYTES = 5L * 1024 * 1024;  // a sentence: well under a minute of audio
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("webm", "ogg", "mp3", "wav", "m4a");
    private static final Map<String, String> CONTENT_TYPE_TO_EXT = Map.of(
            "audio/webm", "webm", "video/webm", "webm", "audio/ogg", "ogg", "audio/mpeg", "mp3",
            "audio/wav", "wav", "audio/x-wav", "wav", "audio/mp4", "m4a", "audio/x-m4a", "m4a");

    private final ExerciseRepository exerciseRepository;
    private final SpeakingAsrClient asrClient;

    @Override
    public ReadAloudResponse score(UUID exerciseId, String item, MultipartFile audio) {
        Exercise exercise = exerciseRepository.findById(exerciseId)
                .orElseThrow(() -> new ResourceNotFoundException("Exercise", exerciseId));
        String reference = referenceOf(exercise, item);
        String extension = validate(audio);

        Path file = null;
        try {
            file = Files.createTempFile("read_aloud_", "." + extension);
            try (InputStream is = audio.getInputStream()) {
                Files.copy(is, file, StandardCopyOption.REPLACE_EXISTING);
            }
            ReadAloudResult result = asrClient.readAloud(file, "read_aloud." + extension, reference);
            ReadAloudResult.Scores scores = result.pronunciation();
            return ReadAloudResponse.builder()
                    .item(item)
                    .referenceText(result.referenceText())
                    .transcript(result.transcript())
                    .completeness(result.completeness())
                    .missedWords(result.missedWords() != null ? result.missedWords() : List.of())
                    .mispronouncedWords(result.mispronouncedWords() != null ? result.mispronouncedWords() : List.of())
                    .accuracy(scores != null ? scores.accuracy() : null)
                    .fluency(scores != null ? scores.fluency() : null)
                    .prosody(scores != null ? scores.prosody() : null)
                    .source(scores != null ? scores.source() : null)
                    .build();
        } catch (IOException e) {
            throw new BadRequestException("AUDIO_UNREADABLE", "The audio file could not be read");
        } finally {
            if (file != null) {
                try {
                    Files.deleteIfExists(file);
                } catch (IOException e) {
                    log.warn("Temporary read-aloud audio not deleted");
                }
            }
        }
    }

    /** The sentence {@code item} of the exercise, or 400 when the exercise has no read-aloud part or no such item. */
    static String referenceOf(Exercise exercise, String item) {
        Map<String, Object> content = exercise.getContent();
        if (content == null || !(content.get("readAloud") instanceof List<?> items) || items.isEmpty()) {
            throw new BadRequestException("READ_ALOUD_NOT_AVAILABLE", "This exercise has no read-aloud part");
        }
        for (Object o : items) {
            if (o instanceof Map<?, ?> m && String.valueOf(m.get("id")).equals(item) && m.get("text") instanceof String t) {
                return t;
            }
        }
        throw new BadRequestException("INVALID_READ_ALOUD_ITEM", "Unknown read-aloud item: " + item);
    }

    private static String validate(MultipartFile audio) {
        if (audio == null || audio.isEmpty()) {
            throw new BadRequestException("AUDIO_TOO_SHORT", "Audio file must not be empty");
        }
        if (audio.getSize() > MAX_BYTES) {
            throw new BadRequestException("AUDIO_TOO_LARGE", "A read-aloud recording must be at most 5 MB");
        }
        String ext = extension(audio.getOriginalFilename(), audio.getContentType());
        if (ext == null || !ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BadRequestException("UNSUPPORTED_AUDIO",
                    "Unsupported audio format. Allowed formats: webm, ogg, mp3, wav, m4a");
        }
        return ext;
    }

    private static String extension(String filename, String contentType) {
        if (filename != null) {
            int dot = filename.lastIndexOf('.');
            if (dot >= 0 && dot < filename.length() - 1) {
                return filename.substring(dot + 1).toLowerCase(Locale.ROOT).trim();
            }
        }
        if (contentType != null && !contentType.isBlank()) {
            return CONTENT_TYPE_TO_EXT.get(contentType.split(";")[0].trim().toLowerCase(Locale.ROOT));
        }
        return null;
    }
}
