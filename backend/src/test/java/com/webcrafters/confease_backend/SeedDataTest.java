package com.webcrafters.confease_backend;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** Docker loads sql/02-cms_data.sql into a new database; the pages show what it holds. */
class SeedDataTest {

    private static final Path SEED = Path.of("src/main/resources/sql/02-cms_data.sql");

    /** The rows of "INSERT INTO table (columns) VALUES (...), (...);" as column -> value lists. */
    private static List<List<String[]>> rows(String table) throws IOException {
        String sql = Files.readString(SEED);
        Matcher insert = Pattern.compile("(?is)INSERT INTO " + table + "\\s*\\(([^)]*)\\)\\s*VALUES(.*?);").matcher(sql);
        assertThat(insert.find()).as("an INSERT INTO %s in the seed data", table).isTrue();
        String[] columns = insert.group(1).split("\\s*,\\s*");
        List<List<String[]>> result = new ArrayList<>();
        Matcher row = Pattern.compile("\\(((?:'[^']*'|[^()'])*)\\)").matcher(insert.group(2));
        while (row.find()) {
            String[] values = row.group(1).split(",(?=(?:[^']*'[^']*')*[^']*$)");
            List<String[]> pairs = new ArrayList<>();
            for (int i = 0; i < columns.length; i++) {
                pairs.add(new String[]{columns[i].trim(), values[i].trim()});
            }
            result.add(pairs);
        }
        return result;
    }

    private static String value(List<String[]> row, String column) {
        return row.stream().filter(p -> p[0].equals(column)).map(p -> p[1]).findFirst().orElse(null);
    }

    // Without it the paper list shows "N/A" for the conference
    @Test
    void eachSeedPaperBelongsToTheConferenceOfItsTrack() throws IOException {
        List<List<String[]>> tracks = rows("track");
        List<List<String[]>> papers = rows("paper");
        assertThat(papers).isNotEmpty();
        for (List<String[]> paper : papers) {
            int track = Integer.parseInt(value(paper, "track_id"));
            String trackConference = value(tracks.get(track - 1), "conference_id");
            assertThat(value(paper, "conference_id")).as("conference of paper %s", value(paper, "title"))
                    .isEqualTo(trackConference);
        }
    }
}
