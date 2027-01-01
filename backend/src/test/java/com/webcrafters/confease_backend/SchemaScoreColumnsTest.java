package com.webcrafters.confease_backend;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Docker builds the database from sql/01-cms_create.sql. Today Hibernate's ddl-auto=update rewrites
 * mismatched columns to match the entities when the backend starts, which hides a column that is too
 * small; without that (ddl-auto validate/none, or the script used on its own) MySQL in strict mode
 * refuses values that don't fit. So the script itself must hold the largest score the pages send.
 */
class SchemaScoreColumnsTest {

    private static final Path SCHEMA = Path.of("src/main/resources/sql/01-cms_create.sql");

    /** Largest value a DECIMAL column declared as "name DECIMAL(p,s)" in the given table can store. */
    private static BigDecimal largestValue(String table, String column) throws IOException {
        String sql = Files.readString(SCHEMA);
        Matcher tableBody = Pattern.compile("(?is)CREATE TABLE " + table + "\\s*\\((.*?)\\)\\s*ENGINE").matcher(sql);
        assertThat(tableBody.find()).as("table %s in the schema", table).isTrue();
        Matcher decimal = Pattern.compile("(?i)\\b" + column + "\\s+DECIMAL\\((\\d+),\\s*(\\d+)\\)").matcher(tableBody.group(1));
        assertThat(decimal.find()).as("%s.%s is a DECIMAL", table, column).isTrue();
        int precision = Integer.parseInt(decimal.group(1));
        int scale = Integer.parseInt(decimal.group(2));
        return BigDecimal.TEN.pow(precision - scale).subtract(BigDecimal.ONE.movePointLeft(scale));
    }

    @Test
    void anOverallScoreOf100Fits() throws IOException {
        // The grading page sends 0-100
        assertThat(largestValue("review", "overall_score")).isGreaterThanOrEqualTo(new BigDecimal("100"));
    }

    @Test
    void aCriterionScoreOf10Fits() throws IOException {
        // Each criterion is scored 0-10
        assertThat(largestValue("review_score", "score")).isGreaterThanOrEqualTo(new BigDecimal("10"));
    }
}
