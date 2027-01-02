package com.webcrafters.confease_backend.service;

import com.webcrafters.confease_backend.model.Conference;
import com.webcrafters.confease_backend.model.Registration;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registration fees, in Malaysian ringgit. The server decides the price; the browser only shows it.
 */
@Service
public class RegistrationPricing {

    public static final String CURRENCY = "MYR";
    static final double STUDENT_FEE = 100.0;
    static final double STANDARD_FEE = 250.0;
    static final double EARLY_BIRD_DISCOUNT = 30.0;
    static final int EARLY_BIRD_DAYS = 30;

    private final Clock clock;

    public RegistrationPricing() {
        this(Clock.systemDefaultZone());
    }

    RegistrationPricing(Clock clock) {
        this.clock = clock;
    }

    /** Students pay the student fee; attendees and authors the standard fee; early bird takes a discount off. */
    public double amountFor(Registration registration) {
        double fee = "student".equals(registration.getRegistration_type()) ? STUDENT_FEE : STANDARD_FEE;
        return Boolean.TRUE.equals(registration.getEarly_bird()) ? fee - EARLY_BIRD_DISCOUNT : fee;
    }

    /** Early bird is for registrations made at least 30 days before the conference starts. */
    public boolean earlyBirdAllowed(Conference conference) {
        if (conference == null || conference.getStart_date() == null) {
            return false;
        }
        LocalDate start = new Date(conference.getStart_date().getTime()).toLocalDate();
        return !LocalDate.now(clock).isAfter(start.minusDays(EARLY_BIRD_DAYS));
    }

    /** Open until the end of the registration deadline day (if the Chair set one), and closed once the conference has finished. */
    public boolean registrationOpen(Conference conference) {
        if (conference == null || "completed".equals(conference.getStatus())) {
            return false;
        }
        if (conference.getRegistration_deadline() == null) {
            return true;
        }
        LocalDate deadline = new Date(conference.getRegistration_deadline().getTime()).toLocalDate();
        return !LocalDate.now(clock).isAfter(deadline);
    }

    public Map<String, Object> priceList() {
        Map<String, Object> prices = new LinkedHashMap<>();
        prices.put("currency", CURRENCY);
        prices.put("student", STUDENT_FEE);
        prices.put("attendee", STANDARD_FEE);
        prices.put("author", STANDARD_FEE);
        prices.put("earlyBirdDiscount", EARLY_BIRD_DISCOUNT);
        prices.put("earlyBirdDays", EARLY_BIRD_DAYS);
        return prices;
    }
}
