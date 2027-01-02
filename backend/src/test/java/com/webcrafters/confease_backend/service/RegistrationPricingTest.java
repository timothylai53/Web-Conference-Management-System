package com.webcrafters.confease_backend.service;

import com.webcrafters.confease_backend.model.Conference;
import com.webcrafters.confease_backend.model.Registration;
import org.junit.jupiter.api.Test;

import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class RegistrationPricingTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 3, 1);
    private final RegistrationPricing pricing = new RegistrationPricing(
            Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));

    private static Registration registration(String type, boolean earlyBird) {
        Registration r = new Registration();
        r.setRegistration_type(type);
        r.setEarly_bird(earlyBird);
        return r;
    }

    private static Conference startingOn(LocalDate date) {
        Conference c = new Conference();
        c.setStart_date(Date.valueOf(date));
        return c;
    }

    @Test
    void studentsPayLessThanEveryoneElse() {
        assertThat(pricing.amountFor(registration("student", false))).isEqualTo(100.0);
        assertThat(pricing.amountFor(registration("attendee", false))).isEqualTo(250.0);
        assertThat(pricing.amountFor(registration("author", false))).isEqualTo(250.0);
    }

    @Test
    void earlyBirdTakesThirtyOff() {
        assertThat(pricing.amountFor(registration("student", true))).isEqualTo(70.0);
        assertThat(pricing.amountFor(registration("attendee", true))).isEqualTo(220.0);
    }

    @Test
    void earlyBirdIsOnlyForRegistrationsThirtyDaysBeforeTheStart() {
        assertThat(pricing.earlyBirdAllowed(startingOn(TODAY.plusDays(30)))).isTrue();
        assertThat(pricing.earlyBirdAllowed(startingOn(TODAY.plusDays(29)))).isFalse();
        // Without a start date nobody can prove they registered early
        assertThat(pricing.earlyBirdAllowed(new Conference())).isFalse();
        assertThat(pricing.earlyBirdAllowed(null)).isFalse();
    }

    // The registration form used to send "professional", which the ENUM does not have
    @Test
    void professionalIsStoredAsAttendee() {
        assertThat(registration("professional", false).getRegistration_type()).isEqualTo("attendee");
        assertThat(registration("Student", false).getRegistration_type()).isEqualTo("student");
    }

    // The conference form says these dates control the workflow, but registration never looked at them
    @Test
    void registrationClosesAfterItsDeadlineOrOnceTheConferenceHasFinished() {
        assertThat(pricing.registrationOpen(new Conference())).isTrue();

        Conference lastDay = new Conference();
        lastDay.setRegistration_deadline(Date.valueOf(TODAY));
        assertThat(pricing.registrationOpen(lastDay)).isTrue();

        Conference late = new Conference();
        late.setRegistration_deadline(Date.valueOf(TODAY.minusDays(1)));
        assertThat(pricing.registrationOpen(late)).isFalse();

        Conference finished = new Conference();
        finished.setStatus("completed");
        assertThat(pricing.registrationOpen(finished)).isFalse();

        assertThat(pricing.registrationOpen(null)).isFalse();
    }
}
