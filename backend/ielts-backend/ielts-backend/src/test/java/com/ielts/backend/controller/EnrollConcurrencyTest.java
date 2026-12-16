package com.ielts.backend.controller;

import com.ielts.backend.repository.EnrollmentRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Not transactional on purpose: the requests must commit in parallel to hit uq_enrollment.
 * The enrollment created here is removed after the test, with the notifications and the email it triggers.
 */
@SpringBootTest
@AutoConfigureMockMvc
class EnrollConcurrencyTest {

    private static final UUID LISTENING_COURSE = UUID.fromString("10000000-0000-0000-0000-000000000002");
    private static final UUID STUDENT_NEW = UUID.fromString("00000000-0000-0000-0000-000000000012");
    private static final int REQUESTS = 8;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    EnrollmentRepository enrollmentRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    private Instant start;

    @BeforeEach
    void rememberStart() {
        start = Instant.now();
    }

    @AfterEach
    void cleanUp() {
        enrollmentRepository.findByUserIdAndCourseId(STUDENT_NEW, LISTENING_COURSE)
                .ifPresent(enrollmentRepository::delete);
        // The committed enrollment notified the learner and the teacher; left behind, they break the notification tests
        Timestamp since = Timestamp.from(start);
        jdbcTemplate.update("DELETE FROM notifications WHERE created_at >= ? AND type IN ('ENROLLMENT_CONFIRMED', "
                + "'NEW_ENROLLMENT')", since);
        jdbcTemplate.update("DELETE FROM email_outbox WHERE created_at >= ? AND template = 'enrollment-confirmed'",
                since);
    }

    @Test
    void concurrentEnrollRequests_createExactlyOneEnrollment_andNeverFail() throws Exception {
        // Other learners may already be enrolled (V6 enrolls student_enrolled), so compare with the count before
        long before = enrollmentRepository.countByCourseIdAndIsActiveTrue(LISTENING_COURSE);
        ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        try {
            for (int i = 0; i < REQUESTS; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return mockMvc.perform(post("/api/courses/{id}/enroll", LISTENING_COURSE)
                                    .with(httpBasic("student_new", "Demo@123")))
                            .andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();

            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> f : results) {
                statuses.add(f.get());
            }
            assertThat(statuses).allMatch(s -> s == 200 || s == 201);
            assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
            assertThat(enrollmentRepository.countByCourseIdAndIsActiveTrue(LISTENING_COURSE)).isEqualTo(before + 1);
        } finally {
            pool.shutdownNow();
        }
    }
}
