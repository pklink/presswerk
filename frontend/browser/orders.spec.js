import {readFileSync} from "node:fs";
import {parseEnv} from "node:util";
import {expect, test} from "@playwright/test";

const {version} = parseEnv(readFileSync(new URL("../../gradle.properties", import.meta.url), "utf8"));

test.beforeAll(async ({request}) => {
    await expect.poll(async () => {
        const response = await request.post("/graphql", {data: {query: "{ clientConfig { currency } }"}});
        return response.status();
    }, {timeout: 30_000}).toBe(200);
});

async function createOrder(page, album, notes) {
    // Arrange
    await page.goto("/orders/new");
    await expect(page.getByRole("heading", {name: "New order"})).toBeVisible();
    await page.getByLabel("Artist", {exact: true}).fill("Smoke test artist");
    await page.getByRole("textbox", {name: "Title *", exact: true}).fill(album);
    await page.getByLabel("Shop").fill("Record shop");
    await page.getByLabel("Price (EUR)", {exact: true}).fill("24.99");
    if (notes !== undefined) {
        await page.getByRole("textbox", {name: "Notes", exact: true}).fill(notes);
    }

    // Act
    await page.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();

    // Assert
    await expect(page.getByRole("heading", {name: album})).toBeVisible();
    await expect(page.locator("#spa-page-notice")).toHaveText("Order saved.");
    await expect(page).toHaveURL(/\/orders\/[0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
    return new URL(page.url()).pathname;
}

test("loads the public dashboard and sends the proxy cookie with client config", async ({page, context, baseURL}) => {
    // Arrange
    await page.setViewportSize({width: 390, height: 844});
    await context.addCookies([{name: "proxy_auth", value: "test", url: baseURL, httpOnly: true}]);
    const bootstrap = page.waitForRequest(request =>
        new URL(request.url()).pathname === "/graphql" && request.postDataJSON()?.query.includes("query ClientConfig"));

    // Act
    const dashboard = await page.goto("/");
    const configRequest = await bootstrap;

    // Assert
    expect(dashboard.status()).toBe(200);
    expect(await configRequest.headerValue("cookie")).toContain("proxy_auth=test");
    expect(await (await configRequest.response()).json()).toEqual({
        data: {clientConfig: {
            preferredLanguages: ["en"],
            currency: "EUR",
            languageVersion: expect.any(String),
            currencyVersion: expect.any(String),
            availableCurrencies: expect.arrayContaining(["EUR", "USD"])
        }}
    });
    await expect(page.getByRole("heading", {name: "Dashboard", exact: true})).toBeVisible();
    await page.getByRole("button", {name: "Settings and app info", exact: true}).click();
    await expect(page.locator("#spa-mobile-menu").getByText(`Version ${version}`, {exact: true})).toBeVisible();
    await expect(page.locator("#spa-stat-open")).toBeVisible();
});

test("aligns dashboard counts when labels wrap on mobile", async ({page}) => {
    // Arrange
    await page.setViewportSize({width: 393, height: 852});

    // Act
    await page.goto("/");

    // Assert
    const counts = page.locator('#spa-dashboard [id^="spa-stat-"]');
    await expect(counts).toHaveCount(3);
    await page.evaluate(() => document.fonts.ready.then(() => null));
    const labelHeights = await page.locator("#spa-dashboard dt").evaluateAll(labels =>
        labels.map(label => label.getBoundingClientRect().height));
    expect(Math.max(...labelHeights)).toBeGreaterThan(Math.min(...labelHeights));
    const countTops = await counts.evaluateAll(elements =>
        elements.map(element => element.getBoundingClientRect().top));
    expect(new Set(countTops).size).toBe(1);
});

test("shows the cover placeholder when a list image fails to load", async ({page}) => {
    // Arrange
    const album = "Unavailable cover smoke test album";
    const coverUrl = "https://example.test/unavailable-cover.jpg";
    await page.route(coverUrl, route => route.abort());
    await page.goto("/orders/new");
    await page.getByRole("textbox", {name: "Title *", exact: true}).fill(album);
    await page.getByLabel("Cover URL", {exact: true}).fill(coverUrl);
    await page.getByRole("button", {name: "Save", exact: true}).click();
    await expect(page.getByRole("heading", {name: album, exact: true})).toBeVisible();

    // Act
    await page.goto(`/orders?q=${encodeURIComponent(album)}`);

    // Assert
    const row = page.getByRole("row").filter({hasText: album});
    await expect(row.locator(".archive-cover")).toBeVisible();
    await expect(row.locator("img")).toHaveCount(0);
});

test("restores list filters when navigating back from an order", async ({page}) => {
    // Arrange
    await page.setViewportSize({width: 390, height: 844});
    const album = "Filtered smoke test album";
    const filtered = `/orders?q=${encodeURIComponent(album)}&status=ordered&sort=artist`;
    const detail = await createOrder(page, album);

    // Act
    await page.goto(filtered);

    // Assert
    await expect(page.getByRole("searchbox")).toHaveValue(album);
    await expect(page.locator("#spa-sort")).toBeHidden();

    // Act
    await page.getByRole("button", {name: "Filters & sorting (1)", exact: true}).click();

    // Assert
    await expect(page.getByRole("combobox", {name: "Sort order", exact: true})).toHaveValue("artist");
    await expect(page.getByRole("checkbox", {name: "Ordered", exact: true})).toBeChecked();
    await expect(page.getByRole("checkbox", {name: "Shipped", exact: true})).not.toBeChecked();

    // Act
    await page.keyboard.press("Escape");
    await page.getByRole("link", {name: album}).click();

    // Assert
    await expect(page).toHaveURL(detail);

    // Act
    await page.goBack();

    // Assert
    await expect(page).toHaveURL(filtered);
    await expect(page.getByRole("link", {name: album})).toBeVisible();
});

test("keeps the order list filters when returning through the navigation", async ({page}) => {
    // Arrange
    const filtered = "/orders?q=Vinyl&status=ordered&status=received&kind=regular&sort=artist";
    await page.goto(filtered);
    const navigation = page.getByRole("navigation");

    // Act
    await navigation.getByRole("link", {name: "Dashboard", exact: true}).click();
    await expect(page).toHaveURL("/");
    await navigation.getByRole("link", {name: "Orders", exact: true}).click();

    // Assert
    await expect(page).toHaveURL(filtered);
    await expect(page.getByRole("searchbox")).toHaveValue("Vinyl");
});

test("restores saved order list filters without the search on a fresh page", async ({page, context}) => {
    // Arrange
    const filters = "status=ordered&status=received&kind=regular&sort=artist";
    await page.goto(`/orders?q=Vinyl&${filters}`);
    await expect(page.getByRole("searchbox")).toHaveValue("Vinyl");
    const reopened = await context.newPage();

    // Act
    await reopened.goto("/orders");

    // Assert
    await expect(reopened).toHaveURL(`/orders?${filters}`);
    await expect(reopened.getByRole("searchbox")).toHaveValue("");
});

test("prefers order list filters from a link over saved filters", async ({page}) => {
    // Arrange
    await page.goto("/orders?q=Vinyl&status=ordered&sort=artist");
    await expect(page.getByRole("searchbox")).toHaveValue("Vinyl");

    // Act
    await page.goto("/orders?q=Record");

    // Assert
    await expect(page).toHaveURL("/orders?q=Record");
    await expect(page.getByRole("searchbox")).toHaveValue("Record");
    await expect(page.locator("#spa-sort")).toHaveValue("release_date");
});

test("resets order list filters and clears the saved selection", async ({page}) => {
    // Arrange
    await page.goto("/orders?q=Vinyl&status=received&kind=regular&sort=artist");
    const filters = page.getByRole("button", {name: "Filters & sorting (2)", exact: true});
    const menu = page.locator("#spa-status-filter");
    const reset = menu.getByRole("button", {name: "Reset view", exact: true});
    await filters.click();

    // Act
    await reset.click();

    // Assert
    await expect(menu).toBeHidden();
    await expect(page).toHaveURL("/orders");
    await page.reload();
    await expect(page).toHaveURL("/orders");
    await expect(page.getByRole("searchbox")).toHaveValue("");
    await expect(page.locator("#spa-sort")).toHaveValue("release_date");
    await page.getByRole("button", {name: "Filters & sorting", exact: true}).click();
    await expect(menu.getByRole("checkbox", {name: "Ordered", exact: true})).toBeChecked();
    await expect(menu.getByRole("checkbox", {name: "Shipped", exact: true})).toBeChecked();
    await expect(menu.getByRole("checkbox", {name: "Received", exact: true})).not.toBeChecked();
    await expect(menu.locator("#spa-order-kind")).toHaveValue("");
    await expect(reset).toBeDisabled();
});

test("redirects legacy order pages and keeps the combined filters", async ({page}) => {
    // Arrange
    const album = "Legacy link smoke test album";
    const detail = await createOrder(page, album);
    const query = new URLSearchParams({q: album, status: "preordered", kind: "regular", sort: "artist"});
    const canonicalQuery = new URLSearchParams(query);
    canonicalQuery.set("status", "ordered");

    // Act
    const list = await page.goto(`/preorders?${query}`);

    // Assert
    expect(list.status()).toBe(200);
    await expect(page).toHaveURL(`/orders?${canonicalQuery}`);
    await expect(page.getByRole("link", {name: "Orders", exact: true})).toHaveAttribute("aria-current", "page");
    await expect(page.getByRole("link", {name: album})).toBeVisible();
    await expect(page.locator("#spa-order-kind")).toHaveValue("regular");
    await expect(page.locator("#spa-sort")).toHaveValue("artist");

    for (const path of ["/orders/new", detail, `${detail}/edit`, `${detail}/delete`]) {
        // Act
        const response = await page.goto(`${path.replace("/orders", "/preorders")}?source=bookmark#spa-main`);

        // Assert
        expect(response.status()).toBe(200);
        await expect(page).toHaveURL(`${path}?source=bookmark#spa-main`);
    }

    // Act
    await page.goto(`/orders?${query}`);

    // Assert
    await expect(page).toHaveURL(`/orders?${canonicalQuery}`);
    await expect(page.getByRole("link", {name: album})).toBeVisible();
});

test("updates preorder classification independently of status and release date", async ({page}) => {
    // Arrange
    const regular = "Classification smoke test regular";
    const preorder = "Classification smoke test preorder";
    await createOrder(page, regular);
    await page.goto("/orders/new");
    await page.getByRole("textbox", {name: "Title *", exact: true}).fill(preorder);
    const checkbox = page.getByRole("checkbox", {name: "Preorder", exact: true});
    await expect(checkbox).not.toBeChecked();
    await page.getByLabel("Release date").fill("2025-01-02");

    // Act
    await checkbox.check();
    await page.getByRole("button", {name: "Save", exact: true}).click();

    // Assert
    await expect(page.getByRole("heading", {name: preorder})).toBeVisible();
    await expect(page.locator("#spa-order-preorder")).toHaveText("Preorder");
    const detail = new URL(page.url()).pathname;

    // Act
    await page.getByRole("button", {name: "Mark as shipped"}).click();

    // Assert
    await expect(page.locator("#spa-order-status")).toContainText("Shipped");
    await expect(page.locator("#spa-order-preorder")).toHaveText("Preorder");
    await page.goto("/");
    await expect(page.locator("#spa-month-2025-01-01").getByRole("link", {name: /Classification/})).toContainText("Preorder");

    // Act
    await page.goto("/orders?q=Classification&kind=invalid");
    await expect(page.getByRole("link", {name: regular})).toBeVisible();
    await expect(page.getByRole("link", {name: preorder})).toBeVisible();
    await page.getByRole("button", {name: "Filters & sorting", exact: true}).click();
    await page.getByLabel("Order type").selectOption("preorder");
    await expect(page.getByRole("button", {name: "Filters & sorting (1)", exact: true})).toBeVisible();
    await page.reload();

    // Assert
    await expect(page.getByRole("link", {name: preorder})).toBeVisible();
    await expect(page.getByRole("link", {name: regular})).toHaveCount(0);

    // Act
    await page.goto(`${detail}/edit`);
    await expect(checkbox).toBeChecked();
    await page.getByRole("textbox", {name: "Notes", exact: true}).fill("Keep the preorder classification");
    await page.getByRole("button", {name: "Save", exact: true}).click();

    // Assert
    await expect(page.getByText("Keep the preorder classification", {exact: true})).toBeVisible();
    await expect(page.locator("#spa-order-preorder")).toHaveText("Preorder");

    // Act
    await page.goto(`${detail}/edit`);
    await expect(checkbox).toBeChecked();
    await checkbox.uncheck();
    await page.getByRole("button", {name: "Save", exact: true}).click();

    // Assert
    await expect(page.locator("#spa-order-status")).toHaveText("Shipped");
    await expect(page.locator("#spa-order-preorder")).toHaveCount(0);
    await page.goto(`${detail}/edit`);
    await expect(checkbox).not.toBeChecked();
    await expect(page.getByLabel("Release date")).toHaveValue("2025-01-02");
});

test("edits an order after opening and reloading its public edit URL", async ({page}) => {
    // Arrange
    await page.setViewportSize({width: 390, height: 844});
    const album = "Editable smoke test album";
    const detail = await createOrder(page, album);
    await expect(page.locator("#spa-order-price")).toHaveText("24.99 EUR");

    // Act
    const edit = await page.goto(`${detail}/edit`);
    const reloaded = await page.reload();

    // Assert
    expect(edit.status()).toBe(200);
    expect(reloaded.status()).toBe(200);
    await expect(page.getByRole("textbox", {name: "Title *", exact: true})).toHaveValue(album);

    // Arrange
    await page.getByRole("textbox", {name: "Title *", exact: true}).fill("Edited smoke test album");
    await page.getByLabel("Shop").clear();

    // Act
    await page.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();

    // Assert
    await expect(page).toHaveURL(detail);
    await expect(page.getByRole("heading", {name: "Edited smoke test album"})).toBeVisible();
    await expect(page.getByText("Record shop")).toHaveCount(0);
});

test("deletes an order only after confirming", async ({page}) => {
    // Arrange
    await page.setViewportSize({width: 390, height: 844});
    const album = "Deletable smoke test album";
    const detail = await createOrder(page, album);

    // Act
    const confirmation = await page.goto(`${detail}/delete`);

    // Assert
    expect(confirmation.status()).toBe(200);
    await expect(page.getByRole("heading", {name: "Really delete this order?"})).toBeVisible();
    await expect(page.locator("#spa-delete-order-id")).toHaveText(`ID: ${detail.split("/").at(-1)}`);

    // Act
    await page.getByRole("link", {name: "Cancel"}).click();

    // Assert
    await expect(page.getByRole("heading", {name: album})).toBeVisible();

    // Arrange
    const moreActions = page.getByRole("button", {name: "More order actions"});
    await moreActions.focus();
    await page.keyboard.press("Enter");
    await page.keyboard.press("Tab");
    await expect(page.getByRole("link", {name: "Delete", exact: true})).toBeFocused();
    await page.keyboard.press("Escape");
    await expect(moreActions).toBeFocused();
    await moreActions.click();
    await page.getByRole("link", {name: "Delete", exact: true}).click();

    // Act
    await page.getByRole("button", {name: "Delete", exact: true}).click();

    // Assert
    await expect(page).toHaveURL("/orders");
    await expect(page.locator("#spa-page-notice")).toHaveText("Order deleted.");

    // Act
    await page.goto(detail);

    // Assert
    await expect(page.getByRole("heading", {name: "Order not found."})).toBeVisible();
});

test("keeps a status selected in the editor after saving and reloading", async ({page}) => {
    // Arrange
    const detail = await createOrder(page, "Status editor smoke test album");
    const status = page.getByLabel("Status", {exact: true});
    await page.getByRole("link", {name: "Edit", exact: true}).click();
    await expect(status).toHaveValue("ORDERED");

    // Act
    // Native select typeahead exercises the browser's input/change sequence.
    await status.press("s");

    // Assert
    await expect(status).toHaveValue("SHIPPED");

    // Act
    await page.getByRole("button", {name: "Save", exact: true}).click();
    await expect(page).toHaveURL(detail);
    await page.reload();

    // Assert
    await expect(page.locator("#spa-order-status")).toHaveText("Shipped");
});

test("serves known routes and distinguishes unknown pages from missing assets", async ({page, request}) => {
    // Arrange
    const id = "019b76d0-0000-7000-8000-000000000042";
    const knownRoutes = ["/orders", "/orders?q=Test&sort=artist", "/orders/new",
        `/orders/${id}`, `/orders/${id}/delete`, `/Orders/${id.toUpperCase()}/Edit/`, "/Settings/"];
    const unknownRoutes = ["/unknown", "/orders/new/edit", `/orders/${id}/status`,
        "/orders/42", "/orders/-42", "/orders/42/edit", "/orders/42/delete", "/preorders/42"];

    for (const path of knownRoutes) {
        // Act
        const response = await request.get(path);

        // Assert
        expect(response.status(), path).toBe(200);
        expect(response.headers()["cache-control"]).toBe("no-cache");
        expect(await response.text()).toContain('<div id="app"></div>');
    }

    for (const path of unknownRoutes) {
        // Act
        const response = await page.goto(path);

        // Assert
        expect(response.status(), path).toBe(404);
        await expect(page.getByRole("heading", {name: "Page not found"})).toBeVisible();
        await expect(page.getByRole("contentinfo").getByText(`Version ${version}`, {exact: true})).toBeVisible();
    }

    // Act
    const asset = await request.get("/assets/missing.js", {headers: {Accept: "text/html"}});

    // Assert
    expect(asset.status()).toBe(404);
    expect(await asset.text()).not.toContain('<div id="app"></div>');
});

test.describe("with a German browser locale", () => {
    test.use({locale: "de-DE"});

    test.afterEach(async ({request}) => {
        const config = await request.post("/graphql", {data: {query: "{ clientConfig { languageVersion currencyVersion } }"}});
        const {data: {clientConfig}} = await config.json();
        const response = await request.post("/graphql", {data: {
            query: `mutation ResetSettings($input: ClientConfigInput!) {
                saveClientConfig(input: $input) { errors { code } }
            }`,
            variables: {input: {
                language: {value: "en", expectedVersion: clientConfig.languageVersion},
                currency: {value: "EUR", expectedVersion: clientConfig.currencyVersion}
            }}
        }});
        expect(await response.json()).toEqual({data: {saveClientConfig: {errors: []}}});
    });

    test("saves format changes and shows the localized format after reloading", async ({page}) => {
        // Arrange
        const album = "Music format smoke test album";
        const format = page.getByRole("combobox", {name: "Format", exact: true});
        const savedFormat = page.locator("#spa-order-format");
        const save = page.getByRole("button", {name: "Save", exact: true});
        await page.goto("/orders/new");
        await page.getByRole("textbox", {name: "Title *", exact: true}).fill(album);
        await page.getByRole("checkbox", {name: "Preorder", exact: true}).check();
        await expect(format).toHaveValue("VINYL");
        await expect(format.locator("option")).toHaveText(["Vinyl", "CD", "SACD", "Cassette", "MiniDisc"]);

        // Act
        await format.selectOption("SACD");
        await save.click();

        // Assert
        await expect(savedFormat).toHaveText("SACD");
        const detail = new URL(page.url()).pathname;

        // Act
        await page.getByRole("link", {name: "Edit", exact: true}).click();
        await expect(format).toHaveValue("SACD");
        await format.selectOption("CASSETTE");
        await save.click();
        await page.getByRole("button", {name: "Mark as shipped"}).click();

        // Assert
        await expect(page.locator("#spa-order-status")).toContainText("Shipped");
        await expect(page.locator("#spa-order-preorder")).toHaveText("Preorder");
        await expect(savedFormat).toHaveText("Cassette");
        const list = `/orders?q=${encodeURIComponent(album)}&kind=preorder`;
        const row = page.getByRole("row").filter({hasText: album});
        await page.goto(list);
        await expect(row).toContainText("Cassette");

        // Act
        await page.goto("/settings");
        await page.locator("#spa-settings-language").selectOption("de");
        await save.click();
        await expect(page.locator("html")).toHaveAttribute("lang", "de");
        await page.setViewportSize({width: 390, height: 844});
        await page.goto(detail);
        await page.reload();

        // Assert
        await expect(savedFormat).toHaveText("Kassette");
        await page.goto(list);
        await expect(row).toContainText("Kassette");
    });

    test("keeps the German order page and navigation within a narrow viewport", async ({page}) => {
        // Arrange
        await page.setViewportSize({width: 375, height: 667});
        await createOrder(page, "Mobile navigation smoke test album");
        await page.goto("/settings");
        await page.locator("#spa-settings-language").selectOption("de");
        await page.getByRole("button", {name: "Save", exact: true}).click();
        const navigation = page.locator("#spa-navigation");
        const orders = navigation.getByRole("link", {name: "Bestellungen", exact: true});
        await orders.click();
        await expect(page.getByRole("heading", {name: "Bestellungen", exact: true})).toBeVisible();
        const filterButton = page.getByRole("button", {name: "Filter & Sortierung", exact: true});
        const searchBox = await page.getByRole("searchbox").boundingBox();
        const filterBox = await filterButton.boundingBox();
        const addBox = await page.locator("#spa-filter-form .order-add").boundingBox();
        expect(searchBox.x).toBeCloseTo(filterBox.x);
        expect(searchBox.x + searchBox.width).toBeCloseTo(addBox.x + addBox.width);
        expect(searchBox.y + searchBox.height).toBeLessThan(filterBox.y);
        expect(filterBox.y + filterBox.height / 2).toBeCloseTo(addBox.y + addBox.height / 2);
        await filterButton.click();
        await expect(page.locator("#spa-status-filter")).toBeInViewport({ratio: 1});
        await expect(page.getByRole("combobox", {name: "Sortierung", exact: true})).toBeVisible();
        await page.keyboard.press("Escape");

        const menuButton = page.getByRole("button", {name: "Einstellungen und App-Infos", exact: true});
        const menu = page.locator("#spa-mobile-menu");

        // Act
        await menuButton.click();
        await expect(menu).toBeInViewport({ratio: 1});
        await expect(navigation.getByRole("link", {name: "Einstellungen"})).toHaveCount(0);
        const appearance = menu.getByLabel("Darstellung");
        await appearance.selectOption("dark");
        await expect(page.locator("html")).toHaveAttribute("data-theme", "dark");
        await appearance.selectOption("system");
        await expect(page.locator("html")).not.toHaveAttribute("data-theme");
        await page.keyboard.press("Escape");
        await expect(menu).toBeHidden();
        await menuButton.click();
        await menu.getByRole("link", {name: "Einstellungen"}).click();
        await expect(menu).toBeHidden();
        await expect(page.getByRole("heading", {name: "Einstellungen", exact: true})).toBeVisible();
        await orders.click();
        await expect(page.getByRole("heading", {name: "Bestellungen", exact: true})).toBeVisible();

        // Assert
        await expect(navigation).toBeInViewport({ratio: 1});
        await expect(orders).toHaveAttribute("aria-current", "page");
        await expect(page.getByRole("link", {name: "Bestellung erfassen"})).toBeInViewport({ratio: 1});
        await expect.poll(() => page.evaluate(() => document.documentElement.scrollWidth)).toBe(375);
    });

    test("shows installation defaults and rejects invalid display currencies", async ({page}) => {
        // Arrange
        const language = page.locator("#spa-settings-language");
        const currency = page.locator("#spa-settings-currency");
        const usdOption = page.locator('#spa-settings-currency-options option[value="USD"]');
        const save = page.getByRole("button", {name: "Save", exact: true});

        // Act
        await page.goto("/settings");

        // Assert
        await expect(language).toHaveValue("en");
        await expect(currency).toHaveValue("EUR");
        await expect(currency).toHaveAttribute("list", "spa-settings-currency-options");
        await expect(usdOption).toHaveAttribute("label", "US Dollar");

        for (const invalid of ["ZZZ", "uſd"]) {
            // Arrange
            await currency.fill(invalid);

            // Act
            await save.click();

            // Assert
            await expect(currency).toHaveAttribute("aria-invalid", "true");
            await expect(page.getByRole("alert")).toHaveText("Enter a valid ISO currency code.");
        }

        // Act
        await page.reload();

        // Assert
        await expect(currency).toHaveValue("EUR");
    });

    test("keeps the language draft when saving display settings cannot be confirmed", async ({page, context}) => {
        // Arrange
        await page.goto("/settings");
        const language = page.locator("#spa-settings-language");
        await language.selectOption("de");
        await page.locator("#spa-settings-currency").fill("usd");
        await context.setOffline(true);
        try {
            // Act
            await page.getByRole("button", {name: "Save", exact: true}).click();

            // Assert
            await expect(page.getByRole("alert")).toContainText("The change could not be confirmed.");
            await expect(page.locator("html")).toHaveAttribute("lang", "en");
            await expect(language).toHaveValue("de");
        } finally {
            await context.setOffline(false);
        }
    });

    test("shares display settings across browsers without changing the order price", async ({baseURL, browser, page}) => {
        // Arrange
        const detail = await createOrder(page, "Display settings smoke test album");
        await expect(page.locator("#spa-order-price")).toHaveText("24.99 EUR");
        await expect(page.getByRole("contentinfo").getByRole("combobox")).toHaveCount(0);
        const filtered = "/orders?kind=regular&status=ordered";
        await page.goto(filtered);
        await page.getByRole("navigation").getByRole("link", {name: "Settings"}).click();
        await page.locator("#spa-settings-language").selectOption("de");
        const other = await browser.newContext({baseURL, locale: "en-US"});
        try {
            const secondBrowser = await other.newPage();
            await secondBrowser.goto("/settings");
            await secondBrowser.getByLabel("Display currency").fill("USD");

            // Act
            await page.getByRole("button", {name: "Save", exact: true}).click();

            // Assert
            await expect(page.getByRole("heading", {name: "Einstellungen"})).toBeVisible();
            await expect(page.locator("html")).toHaveAttribute("lang", "de");
            await expect(page.locator('#spa-settings-currency-options option[value="USD"]'))
                .toHaveAttribute("label", "US-Dollar");

            // Act
            await secondBrowser.getByRole("button", {name: "Save", exact: true}).click();

            // Assert
            await expect(secondBrowser.getByRole("heading", {name: "Einstellungen"})).toBeVisible();
            await expect(secondBrowser.getByLabel("Anzeigewährung")).toHaveValue("USD");

            // Act
            await secondBrowser.goto(detail);

            // Assert
            await expect(secondBrowser.locator("html")).toHaveAttribute("lang", "de");
            await expect(secondBrowser.locator("#spa-order-price")).toHaveText("24,99 USD");

            // Act
            await page.goBack();

            // Assert
            await expect(page).toHaveURL(filtered);
            await expect(page.getByLabel("Bestellart")).toHaveValue("regular");
            await expect(page.getByRole("navigation").getByRole("link", {name: "Bestellungen"}))
                .toHaveAttribute("aria-current", "page");
        } finally {
            await other.close();
        }
    });

    test("preserves the currency draft after another browser saves a change", async ({baseURL, browser, page}) => {
        // Arrange
        await page.goto("/settings");
        const language = page.locator("#spa-settings-language");
        const currency = page.locator("#spa-settings-currency");
        await language.selectOption("de");
        await page.getByRole("button", {name: "Save", exact: true}).click();
        await expect(page.getByRole("heading", {name: "Einstellungen"})).toBeVisible();

        const other = await browser.newContext({baseURL, locale: "en-US"});
        try {
            const secondBrowser = await other.newPage();
            await secondBrowser.goto("/settings");
            await secondBrowser.getByLabel("Anzeigewährung").fill("USD");
            await secondBrowser.getByRole("button", {name: "Speichern", exact: true}).click();
            await expect(secondBrowser.getByRole("status")).toContainText("Einstellungen gespeichert");

            // Arrange
            await currency.fill("CAD");

            // Act
            await page.getByRole("button", {name: "Speichern", exact: true}).click();

            // Assert
            await expect(page.getByRole("alert")).toContainText("Diese Einstellungen wurden woanders geändert.");
            await expect(currency).toHaveValue("CAD");

            // Arrange
            const navigation = page.getByRole("navigation");

            // Act
            await navigation.getByRole("link", {name: "Dashboard", exact: true}).click();
            await navigation.getByRole("link", {name: "Einstellungen", exact: true}).click();

            // Assert
            await expect(language).toHaveValue("de");
            await expect(currency).toHaveValue("USD");
        } finally {
            await other.close();
        }
    });
});

test("filters by multiple statuses and keeps the selection on reload", async ({page, request}) => {
    // Arrange
    for (const status of ["ORDERED", "SHIPPED", "RECEIVED", "CANCELLED"]) {
        const album = `Status filter ${status}`;
        const response = await request.post("/graphql", {data: {
            query: `mutation Create($input: OrderInput!) {
                createOrder(input: $input) { order { album } errors { code } }
            }`,
            variables: {input: {album, status}}
        }});
        expect(await response.json()).toEqual({data: {createOrder: {order: {album}, errors: []}}});
    }
    const filter = page.getByRole("button", {name: /^Filters & sorting(?: \(\d+\))?$/});
    const menu = page.locator("#spa-status-filter");
    const ordered = menu.getByRole("checkbox", {name: "Ordered", exact: true});
    const shipped = menu.getByRole("checkbox", {name: "Shipped", exact: true});
    const received = menu.getByRole("checkbox", {name: "Received", exact: true});
    const cancelled = menu.getByRole("checkbox", {name: "Cancelled", exact: true});
    const results = page.locator("#spa-order-results").getByRole("link");
    const searchUrl = "/orders?q=Status+filter&sort=artist";

    // Act
    await page.goto("/orders");

    // Assert
    await expect(filter).toHaveText("Filters & sorting");
    await expect(menu).toBeHidden();

    // Act
    await filter.click();

    // Assert
    await expect(ordered).toBeChecked();
    await expect(shipped).toBeChecked();
    await expect(received).not.toBeChecked();
    await expect(cancelled).not.toBeChecked();
    await expect(results.filter({hasText: "Status filter"})).toHaveText([
        "Status filter ORDERED", "Status filter SHIPPED"
    ]);

    // Act
    await page.getByRole("heading", {name: "Orders", exact: true}).click();

    // Assert
    await expect(menu).toBeHidden();

    // Act
    await page.getByRole("searchbox").fill("Status filter");
    await filter.click();
    await menu.locator("#spa-sort").selectOption("artist");
    await shipped.uncheck();
    await expect(filter).toHaveText("Filters & sorting (1)");
    await received.check();

    // Assert
    await expect(menu).toBeVisible();
    await expect(filter).toHaveText("Filters & sorting (2)");
    await expect(page).toHaveURL("/orders?q=Status+filter&status=ordered&status=received&sort=artist");
    await expect(results).toHaveText(["Status filter ORDERED", "Status filter RECEIVED"]);

    // Act
    await page.reload();
    await filter.click();

    // Assert
    await expect(ordered).toBeChecked();
    await expect(shipped).not.toBeChecked();
    await expect(received).toBeChecked();
    await expect(cancelled).not.toBeChecked();
    await expect(page.getByRole("searchbox")).toHaveValue("Status filter");
    await expect(page.locator("#spa-sort")).toHaveValue("artist");
    await expect(results).toHaveText(["Status filter ORDERED", "Status filter RECEIVED"]);

    // Act
    await ordered.uncheck();
    await received.uncheck();

    // Assert
    await expect(page).toHaveURL(searchUrl);
    await expect(ordered).toBeChecked();
    await expect(shipped).toBeChecked();
    await expect(received).not.toBeChecked();
    await expect(results).toHaveText(["Status filter ORDERED", "Status filter SHIPPED"]);

    // Act
    await page.keyboard.press("Escape");

    // Assert
    await expect(menu).toBeHidden();
});

test("keeps live search out of the browser history", async ({page}) => {
    // Arrange
    const search = page.getByRole("searchbox");
    const searchUrl = "/orders?q=Abbey+Road";
    await page.goto("/");
    await page.getByRole("navigation").getByRole("link", {name: "Orders", exact: true}).click();

    // Act
    await search.fill("Abb");

    // Assert
    await expect(page).toHaveURL("/orders?q=Abb");

    // Act
    await search.fill("Abbey Road");

    // Assert
    await expect(page).toHaveURL(searchUrl);

    // Act
    await page.getByRole("button", {name: "Filters & sorting", exact: true}).click();
    await page.getByRole("checkbox", {name: "Shipped", exact: true}).uncheck();

    // Assert
    await expect(page).toHaveURL(`${searchUrl}&status=ordered`);

    // Act
    await page.goBack();

    // Assert
    await expect(page).toHaveURL(searchUrl);

    // Act
    await page.goBack();

    // Assert
    await expect(page).toHaveURL("/");
});

test("restores the list scroll position after a failed load and retry", async ({page}) => {
    // Arrange
    await page.setViewportSize({width: 390, height: 844});
    const album = "Scroll restoration album";
    const detail = await createOrder(page, album);
    const id = detail.split("/").at(-1);
    const orders = Array.from({length: 30}, (_, index) => ({
        id: `019b76d0-0000-7000-8000-${String(index + 1).padStart(12, "0")}`,
        artist: "Smoke test artist",
        album: `Record ${index + 1}`,
        shop: "Record shop",
        releaseDate: null,
        status: "ORDERED",
        format: "VINYL"
    }));
    orders.push({...orders[0], id, album});

    const returnResponse = Promise.withResolvers();
    let listRequests = 0;
    await page.route("**/graphql", async route => {
        if (!route.request().postDataJSON().query.includes("query OrderList")) {
            return route.fallback();
        }
        if (++listRequests === 2) {
            await returnResponse.promise;
            return route.fulfill({status: 500});
        }
        await route.fulfill({json: {data: {orders}}});
    });

    const list = "/orders?sort=artist";
    const row = page.getByRole("link", {name: album});

    // Act
    await page.goto(list);
    await row.scrollIntoViewIfNeeded();
    const scrollY = await page.evaluate(() => window.scrollY);

    // Assert
    expect(scrollY).toBeGreaterThan(844);

    // Act
    await row.click();

    // Assert
    await expect(page.getByRole("heading", {name: album})).toBeVisible();

    try {
        // Act
        await page.goBack();

        // Assert
        await expect(page).toHaveURL(list);
        await expect(page.getByRole("status").filter({hasText: "Loading…"})).toBeVisible();
    } finally {
        returnResponse.resolve();
    }

    // Assert
    await expect(page.getByRole("alert")).toHaveText("Could not load data.");

    // Act
    await page.getByRole("button", {name: "Try again"}).click();

    // Assert
    await expect(row).toBeInViewport();
    await expect.poll(() => page.evaluate(() => window.scrollY)).toBeCloseTo(scrollY, 0);
});

test("saves and deletes matching orders independently", async ({page}) => {
    const album = "Duplicate smoke test album";
    const first = await createOrder(page, album, "First pressing");
    const second = await createOrder(page, album, "Replacement pressing");
    expect(second).not.toBe(first);

    await page.goto("/orders");
    const matches = page.getByRole("link", {name: album, exact: true});
    await expect(matches).toHaveCount(2);

    await page.goto(first);
    await expect(page.getByText("First pressing", {exact: true})).toBeVisible();
    const firstId = first.split("/").at(-1);
    await expect(page.locator("#spa-order-id")).toHaveText(`ID: ${firstId}`);
    await page.getByRole("button", {name: "More order actions"}).click();
    await page.getByRole("link", {name: "Delete", exact: true}).click();
    await expect(page.locator("#spa-delete-order-id")).toHaveText(`ID: ${firstId}`);
    await expect(page.getByText("First pressing", {exact: true})).toBeVisible();
    await page.getByRole("button", {name: "Delete", exact: true}).click();

    await expect(matches).toHaveCount(1);
    await matches.click();
    await expect(page).toHaveURL(second);
    const secondId = second.split("/").at(-1);
    await expect(page.locator("#spa-order-id")).toHaveText(`ID: ${secondId}`);
    await page.getByRole("button", {name: "More order actions"}).click();
    await page.getByRole("link", {name: "Delete", exact: true}).click();
    await expect(page.locator("#spa-delete-order-id")).toHaveText(`ID: ${secondId}`);
    await expect(page.getByText("Replacement pressing", {exact: true})).toBeVisible();
});

test("rejects a stale edit without losing the draft", async ({page, context}) => {
    // Arrange
    const detail = await createOrder(page, "Conflicting edit smoke test album");
    const other = await context.newPage();
    await other.goto(`${detail}/edit`);
    await page.goto(`${detail}/edit`);
    await other.getByRole("textbox", {name: "Notes", exact: true}).fill("Keep this draft");
    await page.getByRole("textbox", {name: "Notes", exact: true}).fill("Saved in the first tab");

    await page.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();
    await expect(page.getByText("Saved in the first tab")).toBeVisible();

    // Act
    await other.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();

    // Assert
    await expect(other.locator("#spa-edit-conflict")).toContainText("This edit is out of date.");
    await expect(other.getByRole("textbox", {name: "Notes", exact: true})).toHaveValue("Keep this draft");
});

test("rejects a stale quick action and shows the latest status after refreshing", async ({page, context}) => {
    // Arrange
    await page.setViewportSize({width: 390, height: 844});
    const notes = "Keep this note after the status change";
    const detail = await createOrder(page, "Conflicting quick action smoke test album", notes);
    const other = await context.newPage();
    await other.goto(detail);
    await expect(other.getByRole("button", {name: "Mark as received"})).toBeVisible();
    await page.getByRole("button", {name: "Mark as shipped"}).click();
    await expect(page.locator("#spa-order-status")).toHaveText("Shipped");

    // Act
    await other.getByRole("button", {name: "Mark as received"}).click();

    // Assert
    await expect(other.locator("#spa-status-errors")).toContainText("Please reload and try again.");

    // Act
    await other.getByRole("button", {name: "Refresh order"}).click();

    // Assert
    await expect(other.locator("#spa-order-status")).toHaveText("Shipped");
    await expect(other.getByText(notes, {exact: true})).toBeVisible();
});
