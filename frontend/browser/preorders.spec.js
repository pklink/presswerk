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

async function createPreorder(page, album) {
    // Arrange
    await page.goto("/preorders/new");
    await expect(page.getByRole("heading", {name: "New preorder"})).toBeVisible();
    await page.getByLabel("Artist", {exact: true}).fill("Smoke test artist");
    await page.getByLabel("Album").fill(album);
    await page.getByLabel("Shop").fill("Record shop");
    await page.getByLabel("Price (EUR)", {exact: true}).fill("24.99");

    // Act
    await page.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();

    // Assert
    await expect(page.getByRole("heading", {name: album})).toBeVisible();
    await expect(page.locator("#spa-page-notice")).toHaveText("Preorder saved.");
    return new URL(page.url()).pathname;
}

test("reads and writes preorders on the public URLs", async ({page, context, baseURL}) => {
    // Arrange
    await page.setViewportSize({width: 390, height: 844});
    await context.addCookies([{name: "proxy_auth", value: "test", url: baseURL, httpOnly: true}]);
    const bootstrap = page.waitForRequest(request =>
        new URL(request.url()).pathname === "/graphql" && request.postDataJSON()?.query.includes("query ClientConfig"));
    const album = "Smoke test album";
    const filtered = "/preorders?q=Smoke%20test%20album&status=preordered&sort=artist";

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
    await expect(page.getByRole("contentinfo").getByText(`Version ${version}`, {exact: true})).toBeVisible();
    await expect(page.locator("#spa-stat-open")).toBeVisible();

    // Act
    const detail = await createPreorder(page, album);

    // Assert
    await expect(page.locator("#spa-preorder-price")).toHaveText("24.99 EUR");

    // Act
    await page.goto(filtered);

    // Assert
    await expect(page.getByRole("searchbox")).toHaveValue(album);
    await expect(page.locator("#spa-sort")).toHaveValue("artist");

    // Act
    await page.getByRole("button", {name: "Status (1)", exact: true}).click();

    // Assert
    await expect(page.getByRole("checkbox", {name: "Preordered", exact: true})).toBeChecked();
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

    // Act
    const edit = await page.goto(`${detail}/edit`);
    const reloaded = await page.reload();

    // Assert
    expect(edit.status()).toBe(200);
    expect(reloaded.status()).toBe(200);
    await expect(page.getByLabel("Album")).toHaveValue(album);

    // Arrange
    await page.getByLabel("Album").fill("Edited smoke test album");
    await page.getByLabel("Shop").clear();

    // Act
    await page.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();

    // Assert
    await expect(page).toHaveURL(detail);
    await expect(page.getByRole("heading", {name: "Edited smoke test album"})).toBeVisible();
    await expect(page.getByText("Record shop")).toHaveCount(0);

    // Act
    await page.getByRole("button", {name: "Mark as shipped"}).click();

    // Assert
    await expect(page.locator("#spa-preorder-status")).toHaveText("Shipped");

    // Act
    await page.getByRole("link", {name: "Delete", exact: true}).click();

    // Assert
    await expect(page.getByRole("heading", {name: "Really delete this preorder?"})).toBeVisible();

    // Act
    await page.getByRole("link", {name: "Cancel"}).click();

    // Assert
    await expect(page.getByRole("heading", {name: "Edited smoke test album"})).toBeVisible();

    // Arrange
    await page.getByRole("link", {name: "Delete", exact: true}).click();

    // Act
    await page.getByRole("button", {name: "Delete", exact: true}).click();

    // Assert
    await expect(page).toHaveURL("/preorders");
    await expect(page.locator("#spa-page-notice")).toHaveText("Preorder deleted.");

    // Act
    await page.goto(detail);

    // Assert
    await expect(page.getByRole("heading", {name: "Preorder not found."})).toBeVisible();
});

test("keeps a status selected in the editor after saving and reloading", async ({page}) => {
    // Arrange
    const detail = await createPreorder(page, "Status editor smoke test album");
    const status = page.getByLabel("Status", {exact: true});
    await page.getByRole("link", {name: "Edit", exact: true}).click();
    await expect(status).toHaveValue("PREORDERED");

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
    await expect(page.locator("#spa-preorder-status")).toHaveText("Shipped");
});

test("serves known routes and distinguishes unknown pages from missing assets", async ({page, request}) => {
    // Arrange
    const knownRoutes = ["/preorders", "/preorders?q=Test&sort=artist", "/preorders/new",
        "/preorders/-42", "/preorders/42/delete", "/Preorders/42/Edit/", "/Settings/"];
    const unknownRoutes = ["/unknown", "/preorders/new/edit", "/preorders/42/status"];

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

    test("shares display settings across browsers without changing the preorder price", async ({
        baseURL, browser, page, context, request
    }) => {
        // Arrange
        const language = page.locator("#spa-settings-language");
        const currency = page.locator("#spa-settings-currency");
        const usdOption = page.locator('#spa-settings-currency-options option[value="USD"]');
        const save = page.getByRole("button", {name: "Save", exact: true});

        // Act
        const detail = await createPreorder(page, "Display settings smoke test album");

        // Assert
        await expect(page.locator("#spa-preorder-price")).toHaveText("24.99 EUR");
        await expect(page.getByRole("contentinfo").getByRole("combobox")).toHaveCount(0);

        // Act
        await page.getByRole("navigation").getByRole("link", {name: "Settings"}).click();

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

        // Arrange
        await language.selectOption("de");
        await currency.fill("usd");
        await context.setOffline(true);
        try {
            // Act
            await save.click();

            // Assert
            await expect(page.getByRole("alert")).toContainText("The change could not be confirmed.");
            await expect(page.locator("html")).toHaveAttribute("lang", "en");
            await expect(language).toHaveValue("de");
        } finally {
            await context.setOffline(false);
        }

        // Arrange
        const other = await browser.newContext({baseURL, locale: "en-US"});
        try {
            const secondBrowser = await other.newPage();
            await secondBrowser.goto("/settings");
            await secondBrowser.getByLabel("Display currency").fill("USD");

            await currency.fill("EUR");

            // Act
            await save.click();

            // Assert
            await expect(page.getByRole("heading", {name: "Einstellungen"})).toBeVisible();
            await expect(page.locator("html")).toHaveAttribute("lang", "de");
            await expect(usdOption).toHaveAttribute("label", "US-Dollar");

            // Act
            await secondBrowser.getByRole("button", {name: "Save", exact: true}).click();

            // Assert
            await expect(secondBrowser.getByRole("heading", {name: "Einstellungen"})).toBeVisible();
            await expect(secondBrowser.getByLabel("Anzeigewährung")).toHaveValue("USD");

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

            // Act
            await secondBrowser.goto(detail);

            // Assert
            await expect(secondBrowser.locator("html")).toHaveAttribute("lang", "de");
            await expect(secondBrowser.locator("#spa-preorder-price")).toHaveText("24,99 USD");
        } finally {
            await other.close();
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
        }
    });
});

test("filters by multiple statuses and keeps the selection on reload", async ({page, request}) => {
    // Arrange
    for (const status of ["PREORDERED", "SHIPPED", "RECEIVED", "CANCELLED"]) {
        const album = `Status filter ${status}`;
        const response = await request.post("/graphql", {data: {
            query: `mutation Create($input: PreorderInput!) {
                createPreorder(input: $input) { preorder { album } errors { code } }
            }`,
            variables: {input: {album, status}}
        }});
        expect(await response.json()).toEqual({data: {createPreorder: {preorder: {album}, errors: []}}});
    }
    const filter = page.getByRole("button", {name: /^Status \(\d+\)$/});
    const menu = page.locator("#spa-status-filter");
    const preordered = menu.getByRole("checkbox", {name: "Preordered", exact: true});
    const shipped = menu.getByRole("checkbox", {name: "Shipped", exact: true});
    const received = menu.getByRole("checkbox", {name: "Received", exact: true});
    const cancelled = menu.getByRole("checkbox", {name: "Cancelled", exact: true});
    const results = page.locator("#spa-preorder-results").getByRole("link");
    const searchUrl = "/preorders?q=Status+filter&sort=artist";

    // Act
    await page.goto("/preorders");

    // Assert
    await expect(filter).toHaveText("Status (2)");
    await expect(menu).toBeHidden();

    // Act
    await filter.click();

    // Assert
    await expect(preordered).toBeChecked();
    await expect(shipped).toBeChecked();
    await expect(received).not.toBeChecked();
    await expect(cancelled).not.toBeChecked();
    await expect(results.filter({hasText: "Status filter"})).toHaveText([
        "Status filter PREORDERED", "Status filter SHIPPED"
    ]);

    // Act
    await page.getByRole("heading", {name: "Preorders", exact: true}).click();

    // Assert
    await expect(menu).toBeHidden();

    // Act
    await page.getByRole("searchbox").fill("Status filter");
    await page.locator("#spa-sort").selectOption("artist");
    await filter.click();
    await shipped.uncheck();
    await expect(filter).toHaveText("Status (1)");
    await received.check();

    // Assert
    await expect(menu).toBeVisible();
    await expect(filter).toHaveText("Status (2)");
    await expect(page).toHaveURL("/preorders?q=Status+filter&status=preordered&status=received&sort=artist");
    await expect(results).toHaveText(["Status filter PREORDERED", "Status filter RECEIVED"]);

    // Act
    await page.reload();
    await filter.click();

    // Assert
    await expect(preordered).toBeChecked();
    await expect(shipped).not.toBeChecked();
    await expect(received).toBeChecked();
    await expect(cancelled).not.toBeChecked();
    await expect(page.getByRole("searchbox")).toHaveValue("Status filter");
    await expect(page.locator("#spa-sort")).toHaveValue("artist");
    await expect(results).toHaveText(["Status filter PREORDERED", "Status filter RECEIVED"]);

    // Act
    await preordered.uncheck();
    await received.uncheck();

    // Assert
    await expect(page).toHaveURL(searchUrl);
    await expect(preordered).toBeChecked();
    await expect(shipped).toBeChecked();
    await expect(received).not.toBeChecked();
    await expect(results).toHaveText(["Status filter PREORDERED", "Status filter SHIPPED"]);

    // Act
    await page.keyboard.press("Escape");

    // Assert
    await expect(menu).toBeHidden();
});

test("keeps live search out of the browser history", async ({page}) => {
    // Arrange
    const search = page.getByRole("searchbox");
    const searchUrl = "/preorders?q=Abbey+Road";
    await page.goto("/");
    await page.getByRole("navigation").getByRole("link", {name: "Preorders", exact: true}).click();

    // Act
    await search.fill("Abb");

    // Assert
    await expect(page).toHaveURL("/preorders?q=Abb");

    // Act
    await search.fill("Abbey Road");

    // Assert
    await expect(page).toHaveURL(searchUrl);

    // Act
    await page.getByRole("button", {name: "Status (2)", exact: true}).click();
    await page.getByRole("checkbox", {name: "Shipped", exact: true}).uncheck();

    // Assert
    await expect(page).toHaveURL(`${searchUrl}&status=preordered`);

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
    const detail = await createPreorder(page, album);
    const id = detail.split("/").at(-1);
    const preorders = Array.from({length: 30}, (_, index) => ({
        id: `-${index + 1}`,
        artist: "Smoke test artist",
        album: `Record ${index + 1}`,
        shop: "Record shop",
        releaseDate: null,
        status: "PREORDERED"
    }));
    preorders.push({...preorders[0], id, album});

    const returnResponse = Promise.withResolvers();
    let listRequests = 0;
    await page.route("**/graphql", async route => {
        if (!route.request().postDataJSON().query.includes("query PreorderList")) {
            return route.fallback();
        }
        if (++listRequests === 2) {
            await returnResponse.promise;
            return route.fulfill({status: 500});
        }
        await route.fulfill({json: {data: {preorders}}});
    });

    const list = "/preorders?sort=artist";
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

test("rejects duplicate records and stale writes without losing the draft", async ({page, context}) => {
    // Arrange
    const album = "Conflicting smoke test album";
    const detail = await createPreorder(page, album);
    await page.goto("/preorders/new");
    await page.getByLabel("Artist", {exact: true}).fill("Smoke test artist");
    await page.getByLabel("Album").fill(album);
    await page.getByLabel("Notes").fill("Duplicate draft");

    // Act
    await page.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();

    // Assert
    await expect(page.locator("#spa-editor-artist-errors")).toHaveText("This record has already been added.");
    await expect(page.getByLabel("Notes")).toHaveValue("Duplicate draft");

    // Arrange
    const other = await context.newPage();
    await other.goto(`${detail}/edit`);
    await page.goto(`${detail}/edit`);
    await other.getByLabel("Notes").fill("Keep this draft");
    await page.getByLabel("Notes").fill("Saved in the first tab");

    await page.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();
    await expect(page.getByText("Saved in the first tab")).toBeVisible();

    // Act
    await other.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();

    // Assert
    await expect(other.locator("#spa-edit-conflict")).toContainText("This edit is out of date.");
    await expect(other.getByLabel("Notes")).toHaveValue("Keep this draft");

    // Arrange
    await other.goto(detail);
    await expect(other.getByRole("button", {name: "Mark as received"})).toBeVisible();
    await page.getByRole("button", {name: "Mark as shipped"}).click();
    await expect(page.locator("#spa-preorder-status")).toHaveText("Shipped");

    // Act
    await other.getByRole("button", {name: "Mark as received"}).click();

    // Assert
    await expect(other.locator("#spa-status-errors")).toContainText("Please reload and try again.");
    // Act
    await other.getByRole("button", {name: "Refresh preorder"}).click();

    // Assert
    await expect(other.locator("#spa-preorder-status")).toHaveText("Shipped");
    await expect(other.getByText("Saved in the first tab")).toBeVisible();
});
