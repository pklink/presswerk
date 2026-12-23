package presswerk;

import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.views.View;

import java.util.Map;

@Controller
class PreviewController {
    @Get("/")
    @View("preview")
    Map<String, Object> preview() {
        return Map.of();
    }
}
