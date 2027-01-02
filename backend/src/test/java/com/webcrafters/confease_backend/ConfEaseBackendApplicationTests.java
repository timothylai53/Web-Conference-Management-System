package com.webcrafters.confease_backend;

import com.webcrafters.confease_backend.controller.AdminSummaryController;
import com.webcrafters.confease_backend.model.Conference;
import com.webcrafters.confease_backend.model.Discussion;
import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.Role;
import com.webcrafters.confease_backend.model.Session;
import com.webcrafters.confease_backend.model.User;
import com.webcrafters.confease_backend.model.UserRole;
import com.webcrafters.confease_backend.repository.ConferenceRepository;
import com.webcrafters.confease_backend.repository.DiscussionRepository;
import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.repository.RoleRepository;
import com.webcrafters.confease_backend.repository.SessionRepository;
import com.webcrafters.confease_backend.repository.UserRepository;
import com.webcrafters.confease_backend.repository.UserRoleRepository;
import com.webcrafters.confease_backend.security.TokenService;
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

	@Autowired
	private SessionRepository sessionRepository;

	@Autowired
	private PaperRepository paperRepository;

	@Autowired
	private ConferenceRepository conferenceRepository;

	@Autowired
	private AdminSummaryController adminSummaryController;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RoleRepository roleRepository;

	@Autowired
	private UserRoleRepository userRoleRepository;

	@Autowired
	private TokenService tokenService;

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
	void roomClashQueryFindsOnlyOverlappingSessionsInThatRoom() {
		Session morning = sessionRepository.save(session(4L, "Morning", "2027-03-01 09:00:00", "2027-03-01 10:00:00"));
		sessionRepository.save(session(5L, "Other room", "2027-03-01 09:00:00", "2027-03-01 10:00:00"));

		assertThat(sessionRepository.findOverlapping(4L, ts("2027-03-01 09:30:00"), ts("2027-03-01 10:30:00"), null))
				.extracting(Session::getTitle).containsExactly("Morning");
		// Back to back is fine
		assertThat(sessionRepository.findOverlapping(4L, ts("2027-03-01 10:00:00"), ts("2027-03-01 11:00:00"), null)).isEmpty();
		// A session being moved doesn't clash with itself
		assertThat(sessionRepository.findOverlapping(4L, ts("2027-03-01 09:00:00"), ts("2027-03-01 11:00:00"), morning.getSession_id())).isEmpty();
	}

	@Test
	void apiNeedsALogin() throws Exception {
		mockMvc.perform(get("/api/registrations")).andExpect(status().isUnauthorized());
	}

	// Hibernate writes every column, so MySQL's DEFAULT CURRENT_TIMESTAMP never applied: new papers had no dates
	@Test
	void aNewPaperGetsItsSubmissionTimeFromTheServer() {
		Paper paper = paper("Draft");
		paper.setSubmitted_at(ts("2001-01-01 00:00:00"));

		Paper saved = paperRepository.saveAndFlush(paper);

		assertThat(saved.getSubmitted_at()).isAfter(ts("2020-01-01 00:00:00"));
		assertThat(saved.getLast_updated()).isNotNull();
	}

	@Test
	void editingAPaperMovesLastUpdatedAndKeepsTheSubmissionTime() throws InterruptedException {
		Paper saved = paperRepository.saveAndFlush(paper("Draft"));
		Timestamp submitted = saved.getSubmitted_at();
		Timestamp updated = saved.getLast_updated();
		Thread.sleep(20);

		saved.setTitle("Final");
		Paper edited = paperRepository.saveAndFlush(saved);

		assertThat(edited.getSubmitted_at()).isEqualTo(submitted);
		assertThat(edited.getLast_updated()).isAfter(updated);
	}

	// SQL's "status <> 'completed'" is unknown for NULL, so a conference without a status wasn't counted
	@Test
	void theAdminCountsAConferenceWithoutAStatusAsActive() {
		long before = adminSummaryController.getSummary().getBody().activeConferences();
		conferenceRepository.save(conference("upcoming"));
		conferenceRepository.save(conference("completed"));
		conferenceRepository.save(conference(null));

		long after = adminSummaryController.getSummary().getBody().activeConferences();

		assertThat(after - before).isEqualTo(2);
	}

	// The role was read from the token until it expired (8 hours), whatever the Admin changed meanwhile
	@Test
	void requestsUseTheRoleTheUserHoldsNowNotTheOneInTheirToken() throws Exception {
		Long demoted = userWithRole("demoted@test.com", "Author");
		Long promoted = userWithRole("promoted@test.com", "Chair");

		// Listing every rebuttal is for the Chair
		mockMvc.perform(get("/api/rebuttals").header("Authorization", "Bearer " + tokenService.issue(demoted, "Chair")))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/rebuttals").header("Authorization", "Bearer " + tokenService.issue(promoted, "Author")))
				.andExpect(status().isOk());
	}

	@Test
	void aTokenForADeletedAccountNoLongerWorks() throws Exception {
		mockMvc.perform(get("/api/rebuttals").header("Authorization", "Bearer " + tokenService.issue(987654L, "Chair")))
				.andExpect(status().isUnauthorized());
	}

	private Long userWithRole(String email, String roleName) {
		Role role = roleRepository.findAll().stream()
				.filter(r -> roleName.equals(r.getRole_name()))
				.findFirst()
				.orElseGet(() -> {
					Role r = new Role();
					r.setRole_name(roleName);
					return roleRepository.save(r);
				});
		User user = new User();
		user.setEmail(email);
		user.setPassword_hash("not used");
		user.setFirst_name("Test");
		user.setLast_name("User");
		user = userRepository.save(user);
		UserRole link = new UserRole();
		link.setUser_id(user.getUser_id());
		link.setRole_id(role.getRole_id());
		link.setAssigned_at(new Timestamp(System.currentTimeMillis()));
		userRoleRepository.save(link);
		return user.getUser_id();
	}

	private static Conference conference(String status) {
		Conference conference = new Conference();
		conference.setTitle("Conference " + status);
		conference.setStatus(status);
		return conference;
	}

	private static Paper paper(String title) {
		Paper paper = new Paper();
		paper.setTitle(title);
		paper.setSubmitted_by(3L);
		return paper;
	}

	private static Timestamp ts(String value) {
		return Timestamp.valueOf(value);
	}

	private static Session session(Long roomId, String title, String start, String end) {
		Session s = new Session();
		s.setRoom_id(roomId);
		s.setTitle(title);
		s.setStart_time(ts(start));
		s.setEnd_time(ts(end));
		return s;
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
