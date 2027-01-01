package com.webcrafters.confease_backend.e2e;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.*;
import io.qameta.allure.*;
import org.junit.jupiter.api.*;

import java.io.ByteArrayInputStream;

@Epic("Conference Management System")
@Feature("Paper Submission")
public class PaperSubmissionE2ETest {

    private static Playwright playwright;
    private static Browser browser;

    private BrowserContext context;
    private Page page;

    // Jenkins default; run elsewhere with -De2e.baseUrl=http://127.0.0.1:4200
    private static final String FRONTEND_URL = System.getProperty("e2e.baseUrl", "http://host.docker.internal:4200");

    /* =======================
       Browser lifecycle
       ======================= */

    @BeforeAll
    static void setupBrowser() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(
                new BrowserType.LaunchOptions()
                        .setHeadless(true)
                        .setSlowMo(50)
                        // Unset in Jenkins (Playwright's own Chromium); -De2e.browserChannel=msedge or chrome
                        // uses an installed browser instead
                        .setChannel(System.getProperty("e2e.browserChannel"))
        );
    }

    @AfterAll
    static void closeBrowser() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
    }

    @BeforeEach
    void createContext() {
        context = browser.newContext(
                new Browser.NewContextOptions()
                        .setViewportSize(1280, 1600)
        );
        page = context.newPage();

        page.onDialog(Dialog::accept);
        page.onConsoleMessage(msg ->
                System.out.println("BROWSER LOG: " + msg.text()));
    }

    @AfterEach
    void tearDown(TestInfo info) {
        byte[] screenshot = page.screenshot(
                new Page.ScreenshotOptions().setFullPage(true)
        );
        Allure.addAttachment(
                "Final State - " + info.getDisplayName(),
                new ByteArrayInputStream(screenshot)
        );
        context.close();
    }

    /* =======================
       Test case
       ======================= */

    @Test
    @Severity(SeverityLevel.CRITICAL)
    @Description("Author submits a new paper successfully (Improved Stable Version)")
    void testSuccessfulPaperSubmission() {
        // Unique, so the check below finds this run's paper
        String title = "AI Research Paper (CI) " + System.currentTimeMillis();

        step("Login as Author", () -> {
            page.navigate(FRONTEND_URL);

            jsClick(page.locator("button:has-text('Get Started')"));

            page.locator("input[name='email']").fill("author@scholarsync.com");
            page.locator("input[name='password']").fill("author123");

            jsClick(page.getByRole(
                    AriaRole.BUTTON,
                    new Page.GetByRoleOptions().setName("Sign In")
            ));

            page.waitForSelector(
                    "text=+ Submit New Paper",
                    new Page.WaitForSelectorOptions().setTimeout(15000)
            );
        });

        step("Open paper submission form", () -> {
            jsClick(page.getByRole(
                    AriaRole.BUTTON,
                    new Page.GetByRoleOptions().setName("+ Submit New Paper")
            ));
        });

        step("Step 1 – Select conference", () -> {
            Locator conferenceSelect = page.locator("select[name='conference_id']");

            page.waitForCondition(
                    () -> conferenceSelect.locator("option").count() > 1,
                    new Page.WaitForConditionOptions().setTimeout(20000)
            );

            conferenceSelect.selectOption(new SelectOption().setIndex(1));
            clickNext();
        });

        step("Step 2 – Paper information", () -> {
            page.locator("#paper-title").fill(title);

            Locator trackSelect = page.locator("#paper-track-id");

            page.waitForCondition(
                    () -> trackSelect.locator("option").count() > 1,
                    new Page.WaitForConditionOptions().setTimeout(20000)
            );

            trackSelect.selectOption(new SelectOption().setIndex(1));

            page.locator("#paper-abstractText").fill("Automated submission test.");

            clickNext();
        });

        step("Step 3 – Author information", () -> {
            // Every step stays in the page, so fields are found by id, not by position
            page.locator("#paper-first-name-0").fill("Test");
            page.locator("#paper-last-name-0").fill("User");
            page.locator("#paper-email-0").fill("testuser@example.com");

            page.locator("#paper-affiliation-0").fill("Test University");

            clickNext();
        });

        step("Step 4 – Upload the paper", () -> {
            // A tiny real PDF: the server checks the content, not just the name.
            // Attached in the page because allure-playwright-java 1.1.0 crashes on setInputFiles
            // with Playwright 1.41 (it reads a "files" field the driver no longer sends).
            page.locator("input[type='file']").evaluate("""
                    input => {
                      const files = new DataTransfer();
                      files.items.add(new File(['%PDF-1.4\\n1 0 obj<<>>endobj\\ntrailer<<>>\\n%%EOF\\n'],
                                               'ci-paper.pdf', { type: 'application/pdf' }));
                      input.files = files.files;
                      input.dispatchEvent(new Event('change', { bubbles: true }));
                    }""");
            clickNext();
        });

        step("Step 5 – Keywords & Submit", () -> {

            // Wait for Step 5 to fully render
            page.waitForSelector(
                    "text=Keywords",
                    new Page.WaitForSelectorOptions().setTimeout(15000)
            );

            // Keywords – JS click (most stable)
            jsClick(page.getByText("Machine Learning"));
            jsClick(page.getByText("Deep Learning"));

            // Submit – scroll + JS click (fix viewport issue)
            Locator submitBtn = page.locator("button:has-text('Submit Paper')");
            submitBtn.waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.VISIBLE)
                    .setTimeout(15000));

            submitBtn.scrollIntoViewIfNeeded();
            page.waitForTimeout(500);
            submitBtn.evaluate("el => el.click()");
        });

        step("The paper is in the author's list", () -> {
            Locator saved = page.getByText(title).first();
            Locator reason = page.locator(".error-banner");
            // Either the paper shows up or the page says why it wasn't sent
            saved.or(reason).first().waitFor(new Locator.WaitForOptions().setTimeout(15000));
            Assertions.assertFalse(reason.isVisible(), () -> "The page refused the paper: " + reason.textContent());
            Assertions.assertTrue(saved.isVisible(), "The submitted paper should be listed");
        });
    }

    /* =======================
       Helpers
       ======================= */

    private void clickNext() {
        Locator nextBtn = page.locator("button:has-text('Next'):visible").first();
        nextBtn.waitFor(new Locator.WaitForOptions().setTimeout(15000));
        nextBtn.scrollIntoViewIfNeeded();
        page.waitForTimeout(300);
        nextBtn.evaluate("el => el.click()");
    }

    private void jsClick(Locator locator) {
        locator.waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.VISIBLE)
                .setTimeout(15000));
        locator.scrollIntoViewIfNeeded();
        page.waitForTimeout(300);
        locator.evaluate("el => el.click()");
    }

    @Step("{0}")
    private void step(String name, Runnable action) {
        System.out.println("▶ " + name);
        action.run();
    }
}
