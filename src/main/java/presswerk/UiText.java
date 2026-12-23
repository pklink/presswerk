package presswerk;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.MessageFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.ResourceBundle;

public class UiText {
    private final Locale locale;
    private final ResourceBundle messages;
    private final String currency;

    UiText(String language, String currency) {
        locale = Locale.forLanguageTag(language);
        messages = ResourceBundle.getBundle("messages", locale, ResourceBundle.Control.getNoFallbackControl(
                ResourceBundle.Control.FORMAT_PROPERTIES));
        this.currency = currency;
    }

    public String language() {
        return locale.getLanguage();
    }

    public String message(String key) {
        return messages.getString(key);
    }

    public String coverOf(String album) {
        return new MessageFormat(message("coverOf"), locale).format(new Object[]{album});
    }

    public String status(Preorder.Status value) {
        return message("status." + value.name());
    }

    public String date(LocalDate date) {
        return date == null ? "–" : language().equals("de")
                ? date.format(DateTimeFormatter.ofPattern("dd.MM.uuuu"))
                : date.toString();
    }

    public String month(String date) {
        return LocalDate.parse(date).format(DateTimeFormatter.ofPattern("LLLL uuuu", locale));
    }

    public String price(BigDecimal price) {
        if (price == null) {
            return "–";
        }
        String amount = price.setScale(2, RoundingMode.HALF_UP).toPlainString();
        return (language().equals("de") ? amount.replace('.', ',') : amount) + " " + currency;
    }

    public String priceLabel() {
        return message("price") + " (" + currency + ")";
    }

    public String error(Preorders.FieldError error) {
        return message("error." + error.code().name());
    }
}
