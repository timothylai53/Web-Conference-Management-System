package com.webcrafters.confease_backend.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.persistence.*;
import java.sql.Timestamp;

@Entity
@Table(name = "registration")
public class Registration {

    // Never read from a request body, so save() can't overwrite an existing row
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long registration_id;
    private Long user_id;
    private Long conference_id;
    private String registration_type;
    private Boolean early_bird;
    private String payment_status;
    private Timestamp registered_at;
    @Column(length = MAX_DIETARY_LENGTH)
    private String dietary_requirements;

    public static final int MAX_DIETARY_LENGTH = 255;

    // Getters and Setters
    public Long getRegistration_id() { return registration_id; }
    public void setRegistration_id(Long registration_id) { this.registration_id = registration_id; }

    public Long getUser_id() { return user_id; }
    public void setUser_id(Long user_id) { this.user_id = user_id; }

    public Long getConference_id() { return conference_id; }
    public void setConference_id(Long conference_id) { this.conference_id = conference_id; }

    public String getRegistration_type() { return registration_type; }
    // ENUM('author','attendee','student'); the registration form used to send "professional"
    public void setRegistration_type(String registration_type) {
        String type = Status.normalise(registration_type);
        this.registration_type = "professional".equals(type) ? "attendee" : type;
    }

    public Boolean getEarly_bird() { return early_bird; }
    public void setEarly_bird(Boolean early_bird) { this.early_bird = early_bird; }

    public String getPayment_status() { return payment_status; }
    public void setPayment_status(String payment_status) { this.payment_status = payment_status; }

    public Timestamp getRegistered_at() { return registered_at; }
    public void setRegistered_at(Timestamp registered_at) { this.registered_at = registered_at; }

    public String getDietary_requirements() { return dietary_requirements; }
    /** Trimmed; blank means none. */
    public void setDietary_requirements(String dietary_requirements) {
        String text = dietary_requirements == null ? "" : dietary_requirements.trim();
        this.dietary_requirements = text.isEmpty() ? null : text;
    }
}
