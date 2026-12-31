package com.webcrafters.confease_backend;

import com.webcrafters.confease_backend.model.Discussion;
import com.webcrafters.confease_backend.repository.DiscussionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Starts the whole application against an in-memory H2 database (see application-test.properties).
 * The controller tests only load slices with mocked repositories; this one catches wiring mistakes,
 * entity mappings and repository queries that only fail when everything starts together.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConfEaseBackendApplicationTests {

	@Autowired
	private DiscussionRepository discussionRepository;

	@Autowired
	private MockMvc mockMvc;

	@Test
	void contextLoads() {
		assertThat(discussionRepository).isNotNull();
	}

	@Test
	void discussionQueryRunsAgainstARealDatabase() {
		discussionRepository.save(message(7L, "second", 2000));
		discussionRepository.save(message(7L, "first", 1000));
		discussionRepository.save(message(8L, "other paper", 500));

		List<Discussion> thread = discussionRepository.findByPaperId(7L);

		assertThat(thread).extracting(Discussion::getMessage).containsExactly("first", "second");
	}

	@Test
	void apiNeedsALogin() throws Exception {
		mockMvc.perform(get("/api/registrations")).andExpect(status().isUnauthorized());
	}

	private static Discussion message(Long paperId, String text, long postedAt) {
		Discussion d = new Discussion();
		d.setPaper_id(paperId);
		d.setParticipant_id(1L);
		d.setMessage(text);
		d.setPosted_at(new Timestamp(postedAt));
		return d;
	}
}
