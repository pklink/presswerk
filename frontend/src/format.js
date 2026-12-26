export function formatDate(date, language) {
    if (!date) {
        return "–";
    }
    return language === "de" ? date.replace(/^(.*)-(\d{2})-(\d{2})$/, "$3.$2.$1") : date;
}

export function formatMonth(date, language) {
    const month = Number(date.slice(-5, -3));
    const name = new Intl.DateTimeFormat(language, {month: "long", timeZone: "UTC"})
        .format(new Date(Date.UTC(2000, month - 1, 1)));
    return `${name} ${date.slice(0, -6)}`;
}

export function formatPrice(price, language, currency) {
    if (price == null) {
        return "–";
    }
    const amount = new Intl.NumberFormat(language, {
        useGrouping: false, minimumFractionDigits: 2, maximumFractionDigits: 2
    }).format(price);
    return `${amount} ${currency}`;
}

export function webUrl(value) {
    if (typeof value !== "string" || !/^https?:\/\/[^/?#]/i.test(value) || /[\s\\]/.test(value)) {
        return null;
    }
    try {
        return new URL(value).href;
    } catch {
        return null;
    }
}
