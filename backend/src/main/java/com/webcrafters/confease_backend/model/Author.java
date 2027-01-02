package com.webcrafters.confease_backend.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;

@Entity
@Table(name = "author")
public class Author {

    // Never read from a request body, so save() can't overwrite an existing row
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long author_id;
    private Long paper_id;
    private Long user_id;
    private Integer author_order;
    // The paper form calls it is_corresponding_author
    @JsonProperty("is_corresponding_author")
    @JsonAlias("is_corresponding")
    private Boolean is_corresponding;
    // Co-authors don't need an account, so their details are stored here
    @Column(length = 100)
    private String first_name;
    @Column(length = 100)
    private String last_name;
    @Column(length = 255)
    private String email;
    @Column(length = 255)
    private String affiliation;

    // Getters and Setters
    public Long getAuthor_id() { return author_id; }
    public void setAuthor_id(Long author_id) { this.author_id = author_id; }

    public Long getPaper_id() { return paper_id; }
    public void setPaper_id(Long paper_id) { this.paper_id = paper_id; }

    public Long getUser_id() { return user_id; }
    public void setUser_id(Long user_id) { this.user_id = user_id; }

    public Integer getAuthor_order() { return author_order; }
    public void setAuthor_order(Integer author_order) { this.author_order = author_order; }

    public Boolean getIs_corresponding() { return is_corresponding; }
    public void setIs_corresponding(Boolean is_corresponding) { this.is_corresponding = is_corresponding; }

    public String getFirst_name() { return first_name; }
    public void setFirst_name(String first_name) { this.first_name = first_name; }

    public String getLast_name() { return last_name; }
    public void setLast_name(String last_name) { this.last_name = last_name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getAffiliation() { return affiliation; }
    public void setAffiliation(String affiliation) { this.affiliation = affiliation; }
}
