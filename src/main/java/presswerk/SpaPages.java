package presswerk;

import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.server.types.files.StreamedFile;

@Controller("/app")
class SpaPages {
    @Get(uris = {"/", "/preorders", "/preorders/{id:-?[0-9]+}", "/preorders/new",
            "/preorders/{id:-?[0-9]+}/edit", "/preorders/{id:-?[0-9]+}/delete"}, produces = MediaType.TEXT_HTML)
    HttpResponse<StreamedFile> index() {
        var index = getClass().getResourceAsStream("/spa/index.html");
        if (index == null) {
            return HttpResponse.notFound();
        }
        return HttpResponse.ok(new StreamedFile(index, MediaType.TEXT_HTML_TYPE))
                .header(HttpHeaders.CACHE_CONTROL, "no-cache");
    }
}
