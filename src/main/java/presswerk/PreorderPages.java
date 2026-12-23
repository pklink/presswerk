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
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@Controller
@Produces(MediaType.TEXT_HTML)
@ExecuteOn(TaskExecutors.BLOCKING)
class PreorderPages {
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
        var preorder = requirePreorder(id);
        var model = new HashMap<String, Object>();
        model.put("record", preorder);
        model.put("cover", webUrl(preorder.coverUrl()));
        model.put("article", webUrl(preorder.articleUrl()));
        model.put("order", webUrl(preorder.orderUrl()));
        return pages.render(request, "preorder", model);
    }

    @Post(uri = "/locale", consumes = MediaType.APPLICATION_FORM_URLENCODED)
    HttpResponse<?> locale(HttpRequest<?> request, @Body Map<String, String> form) {
        return HttpResponse.seeOther(pages.switchLanguage(request, form));
    }

    private Preorder requirePreorder(long id) throws SQLException {
        var preorder = preorders.find(id);
        if (preorder == null) {
            throw new HttpStatusException(HttpStatus.NOT_FOUND, "Preorder not found");
        }
        return preorder;
    }

    private static Preorder.Status status(String value) {
        try {
            return Preorder.Status.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String webUrl(String value) {
        if (value != null) {
            try {
                URI url = URI.create(value);
                if (url.getHost() != null && ("https".equalsIgnoreCase(url.getScheme())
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
