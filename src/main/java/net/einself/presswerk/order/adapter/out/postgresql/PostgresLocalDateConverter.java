package net.einself.presswerk.order.adapter.out.postgresql;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.core.convert.ConversionContext;
import io.micronaut.data.model.runtime.convert.DatabaseTypeConversionContext;
import io.micronaut.data.model.runtime.convert.ResultReaderAttributeConverter;
import io.micronaut.data.runtime.mapper.ResultReader;
import jakarta.inject.Singleton;

import java.time.LocalDate;

@Singleton
class PostgresLocalDateConverter implements ResultReaderAttributeConverter<LocalDate, LocalDate> {
    @Override
    public LocalDate convertToPersistedValue(@Nullable LocalDate value, ConversionContext context) {
        return value;
    }

    @Override
    public LocalDate convertToEntityValue(@Nullable LocalDate value, ConversionContext context) {
        return value;
    }

    @Override
    public <R, I> LocalDate readFromResultSet(DatabaseTypeConversionContext context, ResultReader<R, I> reader,
                                              R resultSet, I column) {
        String date = reader.readString(resultSet, column);
        if (date == null) {
            return null;
        }
        // Avoid the legacy JDBC calendar and parse the year-zero leap day in the ISO calendar.
        if (date.startsWith("0001-") && date.endsWith(" BC")) {
            date = "0000" + date.substring(4, date.length() - 3);
        }
        return LocalDate.parse(date);
    }
}
