package com.rentbuild.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PerfDataGeneratorTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "jdbc:mysql://localhost:3306/perf",
            "jdbc:mysql://127.0.0.1:3307/perf?rewriteBatchedStatements=true",
            "jdbc:mysql://perf-mysql:3306/perf"})
    void acceptsLocalDatabases(String url) {
        assertThat(PerfDataGenerator.isLocalDatabase(url)).isTrue();
        assertThat(generator(url)).isNotNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "jdbc:mysql://mysql-rentbuild-demo.aivencloud.com:12345/defaultdb?sslMode=REQUIRED",
            "jdbc:mysql://localhost.evil.com:3306/perf",
            "jdbc:mysql://localhost:3306,db.example.com:3306/perf",
            "jdbc:mysql:loadbalance://localhost:3306/perf",
            "jdbc:mysql://[not a host/perf",
            "mysql://localhost:3306/perf"})
    void refusesAnythingElse(String url) {
        assertThat(PerfDataGenerator.isLocalDatabase(url)).isFalse();
        assertThatThrownBy(() -> generator(url))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Perf data may only be generated on a local database");
    }

    private PerfDataGenerator generator(String url) {
        return new PerfDataGenerator(null, null, null, 10, 1, 1, url);
    }
}
