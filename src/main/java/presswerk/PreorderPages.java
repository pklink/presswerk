package presswerk;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.PathVariable;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.Produces;
import io.micronaut.http.exceptions.HttpStatusException;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.views.ModelAndView;

import java.net.URI;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@Produces(MediaType.TEXT_HTML)
@ExecuteOn(TaskExecutors.BLOCKING)
class PreorderPages {
    public record Input(String name, String type) {}

    private static final List<Input> INPUTS = List.of(
            new Input("artist", "text"), new Input("album", "text"), new Input("shop", "text"),
            new Input("orderedAt", "date"), new Input("releaseDate", "date"), new Input("price", "number"),
            new Input("coverUrl", "url"), new Input("articleUrl", "url"), new Input("orderUrl", "url"));

    private final Preorders preorders;
    private final UiPages pages;

    PreorderPages(Preorders preorders, UiPages pages) {
        this.preorders = preorders;
        this.pages = pages;
    }

    @Get("/")
    HttpResponse<ModelAndView<Map<String, Object>>> dashboard(HttpRequest<?> request) throws SQLException {
        return pages.render(request, "dashboard", Map.of("dashboard", preorders.dashboard()));
    }

    @Get("/preorders")
    HttpResponse<ModelAndView<Map<String, Object>>> index(HttpRequest<?> request) throws SQLException {
        String q = request.getParameters().getFirst("q").orElse("");
        String statusValue = request.getParameters().getFirst("status").orElse("");
        var status = status(statusValue);
        boolean byArtist = request.getParameters().getFirst("sort").filter("artist"::equals).isPresent();
        var sort = byArtist ? Preorders.Sort.ARTIST : Preorders.Sort.RELEASE_DATE;
        return pages.render(request, "preorders", Map.of(
                "records", preorders.list(q, status, sort),
                "q", q, "selectedStatus", status == null ? "" : status.name().toLowerCase(Locale.ROOT),
                "byArtist", byArtist, "statuses", Preorder.Status.values()));
    }

    @Get("/preorders/{id}")
    HttpResponse<ModelAndView<Map<String, Object>>> detail(HttpRequest<?> request, @PathVariable long id)
            throws SQLException {
        return renderDetail(request, requirePreorder(id), HttpStatus.OK, List.of());
    }

    @Get("/preorders/new")
    HttpResponse<?> newPreorder(HttpRequest<?> request) throws SQLException {
        return renderForm(request, null, null, Map.of(
                "status", "preordered", "orderedAt", LocalDate.now(ZoneOffset.UTC).toString()), List.of());
    }

    @Get("/preorders/{id}/edit")
    HttpResponse<?> edit(HttpRequest<?> request, @PathVariable long id) throws SQLException {
        var preorder = requirePreorder(id);
        var input = new HashMap<String, Object>();
        input.put("artist", preorder.artist());
        input.put("album", preorder.album());
        input.put("shop", preorder.shop());
        input.put("orderedAt", preorder.orderedAt());
        input.put("releaseDate", preorder.releaseDate());
        input.put("status", preorder.status().name().toLowerCase(Locale.ROOT));
        input.put("coverUrl", preorder.coverUrl());
        input.put("articleUrl", preorder.articleUrl());
        input.put("orderUrl", preorder.orderUrl());
        input.put("notes", preorder.notes());
        input.put("price", preorder.price() == null ? null : preorder.price().toPlainString());
        return renderForm(request, id, (String) input.get("status"), input, List.of());
    }

    @Post(uri = "/preorders", consumes = MediaType.APPLICATION_FORM_URLENCODED)
    HttpResponse<?> create(HttpRequest<?> request, @Body Map<String, String> form) throws SQLException {
        pages.checkCsrf(request, form.get("_csrf"));
        var result = preorders.create(form);
        if (result.preorder() == null) {
            return renderForm(request, null, null, form, result.errors());
        }
        return pages.redirect(request, "/preorders/" + result.preorder().id(), "saved");
    }

    @Post(uri = "/preorders/{id}", consumes = MediaType.APPLICATION_FORM_URLENCODED)
    HttpResponse<?> update(HttpRequest<?> request, @PathVariable long id, @Body Map<String, String> form)
            throws SQLException {
        pages.checkCsrf(request, form.get("_csrf"));
        String previousStatus = form.get("previous_status");
        var input = new HashMap<>(form);
        if (previousStatus != null && previousStatus.equals(input.get("status"))) {
            input.remove("status");
        }
        var result = preorders.update(id, input);
        if (result.preorder() == null) {
            if (result.errors().getFirst().code() == Preorders.ErrorCode.NOT_FOUND) {
                throw notFound();
            }
            return renderForm(request, id, previousStatus, form, result.errors());
        }
        return pages.redirect(request, "/preorders/" + id, "savedChanges");
    }

    @Post(uri = "/preorders/{id}/status", consumes = MediaType.APPLICATION_FORM_URLENCODED)
    HttpResponse<?> quickStatus(HttpRequest<?> request, @PathVariable long id, @Body Map<String, String> form)
            throws SQLException {
        pages.checkCsrf(request, form.get("_csrf"));
        var expected = status(form.get("expected"));
        var target = status(form.get("target"));
        if (expected == null || target == null) {
            throw new HttpStatusException(HttpStatus.BAD_REQUEST, "Invalid status");
        }
        var result = preorders.quickUpdateStatus(id, expected, target);
        if (result.preorder() == null) {
            return renderDetail(request, requirePreorder(id), HttpStatus.CONFLICT, result.errors());
        }
        return pages.redirect(request, "/preorders/" + id, "statusUpdated");
    }

    @Get("/preorders/{id}/delete")
    HttpResponse<?> confirmDelete(HttpRequest<?> request, @PathVariable long id) throws SQLException {
        return pages.render(request, "confirm-delete", Map.of("record", requirePreorder(id)));
    }

    @Post(uri = "/preorders/{id}/delete", consumes = MediaType.APPLICATION_FORM_URLENCODED)
    HttpResponse<?> delete(HttpRequest<?> request, @PathVariable long id, @Body Map<String, String> form)
            throws SQLException {
        pages.checkCsrf(request, form.get("_csrf"));
        if (preorders.delete(id).preorder() == null) {
            throw notFound();
        }
        return pages.redirect(request, "/preorders", "deleted");
    }

    private HttpResponse<ModelAndView<Map<String, Object>>> renderDetail(
            HttpRequest<?> request, Preorder preorder, HttpStatus status, List<Preorders.FieldError> errors) {
        var model = new HashMap<String, Object>();
        model.put("record", preorder);
        model.put("cover", webUrl(preorder.coverUrl()));
        model.put("article", webUrl(preorder.articleUrl()));
        model.put("order", webUrl(preorder.orderUrl()));
        model.put("errors", errors);
        return pages.render(request, status, "preorder", "/preorders/" + preorder.id(), model);
    }

    private HttpResponse<?> renderForm(HttpRequest<?> request, Long id, String previousStatus, Map<String, ?> input,
                                       List<Preorders.FieldError> errors) throws SQLException {
        var model = new HashMap<String, Object>();
        var records = preorders.list(null, null, Preorders.Sort.ARTIST);
        model.put("artists", records.stream().map(Preorder::artist).filter(PreorderPages::hasText).distinct().toList());
        model.put("shops", records.stream().map(Preorder::shop).filter(PreorderPages::hasText).distinct().sorted().toList());
        model.put("id", id);
        model.put("previousStatus", previousStatus);
        model.put("input", input);
        model.put("inputs", INPUTS);
        model.put("statuses", Preorder.Status.values());
        model.put("fieldErrors", errors.stream().collect(Collectors.groupingBy(Preorders.FieldError::field)));
        return pages.render(request, errors.isEmpty() ? HttpStatus.OK : HttpStatus.UNPROCESSABLE_ENTITY,
                "preorder-form", id == null ? "/preorders/new" : "/preorders/" + id + "/edit", model);
    }

    @Post(uri = "/locale", consumes = MediaType.APPLICATION_FORM_URLENCODED)
    HttpResponse<?> locale(HttpRequest<?> request, @Body Map<String, String> form) {
        return HttpResponse.seeOther(pages.switchLanguage(request, form));
    }

    private Preorder requirePreorder(long id) throws SQLException {
        var preorder = preorders.find(id);
        if (preorder == null) {
            throw notFound();
        }
        return preorder;
    }

    private static Preorder.Status status(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Preorder.Status.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static HttpStatusException notFound() {
        return new HttpStatusException(HttpStatus.NOT_FOUND, "Preorder not found");
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String webUrl(String value) {
        if (value != null) {
            try {
                URI url = URI.create(value);
                if (url.getRawAuthority() != null && ("https".equalsIgnoreCase(url.getScheme())
                        || "http".equalsIgnoreCase(url.getScheme()))) {
                    return value;
                }
            } catch (IllegalArgumentException ignored) {
                // Legacy records may contain non-URL text.
            }
        }
        return null;
    }
}
