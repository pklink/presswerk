package net.einself.presswerk.order.adapter.out.sqlite;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.data.annotation.GeneratedValue;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;
import io.micronaut.data.annotation.Query;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.GenericRepository;
import net.einself.presswerk.order.application.Order;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@JdbcRepository(dialect = Dialect.ANSI)
interface OrderRepository extends GenericRepository<OrderRepository.Row, Long> {
    @MappedEntity("orders")
    record Row(@Id @GeneratedValue @Nullable Long id, @Nullable String artist, String album, @Nullable String shop,
               @Nullable String orderedAt, @Nullable String releaseDate, String status,
               @Nullable String coverUrl, @Nullable String articleUrl, @Nullable String orderUrl,
               @Nullable String notes, String insertedAt, String updatedAt, @Nullable BigDecimal price,
               long version, boolean preorder) {
        Order toOrder() {
            return new Order(id, artist, album, shop, date(orderedAt), date(releaseDate),
                    Order.Status.valueOf(status.toUpperCase(Locale.ROOT)), coverUrl, articleUrl, orderUrl,
                    notes, timestamp(insertedAt), timestamp(updatedAt), price, version, preorder);
        }

        private static LocalDate date(String value) {
            return value == null ? null : LocalDate.parse(value);
        }

        private static Instant timestamp(String value) {
            // Phoenix stored UTC timestamps with a space separator and without a zone suffix.
            String iso = value.replace(' ', 'T');
            return Instant.parse(iso.endsWith("Z") ? iso : iso + "Z");
        }
    }

    String FILTERED = """
            SELECT * FROM orders
            WHERE (:pattern IS NULL OR artist LIKE :pattern ESCAPE '!' OR album LIKE :pattern ESCAPE '!')
              AND (:status IS NULL OR status = :status)
            """;

    Optional<Row> findById(long id);

    Row save(Row row);

    void deleteById(long id);

    @Query("""
            UPDATE orders
            SET artist = :artist, album = :album, shop = :shop, ordered_at = :orderedAt,
                release_date = :releaseDate, status = :status, cover_url = :coverUrl,
                article_url = :articleUrl, order_url = :orderUrl, notes = :notes, price = :price,
                preorder = :preorder, updated_at = :updatedAt, version = version + 1
            WHERE id = :id AND version = :expectedVersion
            """)
    int updateDetails(long id, long expectedVersion, @Nullable String artist, String album, @Nullable String shop,
                      @Nullable String orderedAt, @Nullable String releaseDate, String status,
                      @Nullable String coverUrl, @Nullable String articleUrl, @Nullable String orderUrl,
                      @Nullable String notes, @Nullable BigDecimal price, String updatedAt, boolean preorder);

    @Query("""
            UPDATE orders SET status = :target, updated_at = :updatedAt, version = version + 1
            WHERE id = :id AND status = :expected
            """)
    int updateStatus(long id, String expected, String target, String updatedAt);

    @Query(FILTERED + "ORDER BY lower(artist), lower(album), id")
    List<Row> listByArtist(@Nullable String pattern, @Nullable String status);

    @Query(FILTERED + "ORDER BY release_date IS NULL, release_date, lower(artist), id")
    List<Row> listByReleaseDate(@Nullable String pattern, @Nullable String status);

    @Query("""
            SELECT EXISTS (
                SELECT 1 FROM orders
                WHERE coalesce(artist, '') = coalesce(:artist, '') AND album = :album AND id IS NOT :id
            )
            """)
    boolean duplicate(@Nullable Long id, @Nullable String artist, String album);
}
