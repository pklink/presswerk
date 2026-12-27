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
    await page.goto("/preorders/new");
    await expect(page.getByRole("heading", {name: "New preorder"})).toBeVisible();
    await page.getByLabel("Artist", {exact: true}).fill("Smoke test artist");
    await page.getByLabel("Album").fill(album);
    await page.getByLabel("Shop").fill("Record shop");
    await page.getByLabel("Price (EUR)", {exact: true}).fill("24.99");
    await page.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();
    await expect(page.getByRole("heading", {name: album})).toBeVisible();
    await expect(page.locator("#spa-page-notice")).toHaveText("Preorder saved.");
    return new URL(page.url()).pathname;
}

test("reads and writes preorders on the public URLs", async ({page, context, baseURL}) => {
    await page.setViewportSize({width: 390, height: 844});
    await context.addCookies([{name: "proxy_auth", value: "test", url: baseURL, httpOnly: true}]);
    const bootstrap = page.waitForRequest(request =>
        new URL(request.url()).pathname === "/graphql" && request.postDataJSON()?.query.includes("query ClientConfig"));
    expect((await page.goto("/")).status()).toBe(200);
    const configRequest = await bootstrap;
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
    const album = "Smoke test album";
    const detail = await createPreorder(page, album);
    await expect(page.locator("#spa-preorder-price")).toHaveText("24.99 EUR");
    const filtered = "/preorders?q=Smoke%20test%20album&status=preordered&sort=artist";
    await page.goto(filtered);
    await expect(page.getByRole("searchbox")).toHaveValue(album);
    await expect(page.locator("#spa-status-filter")).toHaveValue("preordered");
    await expect(page.locator("#spa-sort")).toHaveValue("artist");
    await page.getByRole("link", {name: album}).click();
    await expect(page).toHaveURL(detail);
    await page.goBack();
    await expect(page).toHaveURL(filtered);
    await expect(page.getByRole("link", {name: album})).toBeVisible();

    expect((await page.goto(`${detail}/edit`)).status()).toBe(200);
    expect((await page.reload()).status()).toBe(200);
    await expect(page.getByLabel("Album")).toHaveValue(album);
    await page.getByLabel("Album").fill("Edited smoke test album");
    await page.getByLabel("Shop").clear();
    await page.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();
    await expect(page).toHaveURL(detail);
    await expect(page.getByRole("heading", {name: "Edited smoke test album"})).toBeVisible();
    await expect(page.getByText("Record shop")).toHaveCount(0);
    await page.getByRole("button", {name: "Mark as shipped"}).click();
    await expect(page.locator("#spa-preorder-status")).toHaveText("Shipped");

    await page.getByRole("link", {name: "Delete", exact: true}).click();
    await expect(page.getByRole("heading", {name: "Really delete this preorder?"})).toBeVisible();
    await page.getByRole("link", {name: "Cancel"}).click();
    await expect(page.getByRole("heading", {name: "Edited smoke test album"})).toBeVisible();
    await page.getByRole("link", {name: "Delete", exact: true}).click();
    await page.getByRole("button", {name: "Delete", exact: true}).click();
    await expect(page).toHaveURL("/preorders");
    await expect(page.locator("#spa-page-notice")).toHaveText("Preorder deleted.");
    await page.goto(detail);
    await expect(page.getByRole("heading", {name: "Preorder not found."})).toBeVisible();
});

test("serves known routes and distinguishes unknown pages from missing assets", async ({page, request}) => {
    for (const path of ["/preorders", "/preorders?q=Test&sort=artist", "/preorders/new",
        "/preorders/-42", "/preorders/42/delete", "/Preorders/42/Edit/", "/Settings/"]) {
        const response = await request.get(path);
        expect(response.status(), path).toBe(200);
        expect(response.headers()["cache-control"]).toBe("no-cache");
        expect(await response.text()).toContain('<div id="app"></div>');
    }

    for (const path of ["/unknown", "/preorders/new/edit", "/preorders/42/status"]) {
        expect((await page.goto(path)).status(), path).toBe(404);
        await expect(page.getByRole("heading", {name: "Page not found"})).toBeVisible();
        await expect(page.getByRole("contentinfo").getByText(`Version ${version}`, {exact: true})).toBeVisible();
    }

    const asset = await request.get("/assets/missing.js", {headers: {Accept: "text/html"}});
    expect(asset.status()).toBe(404);
    expect(await asset.text()).not.toContain('<div id="app"></div>');
});

test.describe("with a German browser locale", () => {
    test.use({locale: "de-DE"});

    test("shares display settings across browsers without changing the preorder price", async ({
        baseURL, browser, page, context, request
    }) => {
        const detail = await createPreorder(page, "Display settings smoke test album");
        await expect(page.locator("#spa-preorder-price")).toHaveText("24.99 EUR");
        await expect(page.getByRole("contentinfo").getByRole("combobox")).toHaveCount(0);
        await page.getByRole("navigation").getByRole("link", {name: "Settings"}).click();

        const language = page.locator("#spa-settings-language");
        const currency = page.locator("#spa-settings-currency");
        const usdOption = page.locator('#spa-settings-currency-options option[value="USD"]');
        const save = page.getByRole("button", {name: "Save", exact: true});
        await expect(language).toHaveValue("en");
        await expect(currency).toHaveValue("EUR");
        await expect(currency).toHaveAttribute("list", "spa-settings-currency-options");
        await expect(usdOption).toHaveAttribute("label", "US Dollar");
        for (const invalid of ["ZZZ", "uſd"]) {
            await currency.fill(invalid);
            await save.click();
            await expect(currency).toHaveAttribute("aria-invalid", "true");
            await expect(page.getByRole("alert")).toHaveText("Enter a valid ISO currency code.");
        }
        await page.reload();
        await expect(currency).toHaveValue("EUR");

        await language.selectOption("de");
        await currency.fill("usd");
        await context.setOffline(true);
        try {
            await save.click();
            await expect(page.getByRole("alert")).toContainText("The change could not be confirmed.");
            await expect(page.locator("html")).toHaveAttribute("lang", "en");
            await expect(language).toHaveValue("de");
        } finally {
            await context.setOffline(false);
        }

        const other = await browser.newContext({baseURL, locale: "en-US"});
        try {
            const secondBrowser = await other.newPage();
            await secondBrowser.goto("/settings");
            await secondBrowser.getByLabel("Display currency").fill("USD");

            await currency.fill("EUR");
            await save.click();
            await expect(page.getByRole("heading", {name: "Einstellungen"})).toBeVisible();
            await expect(page.locator("html")).toHaveAttribute("lang", "de");
            await expect(usdOption).toHaveAttribute("label", "US-Dollar");

            await secondBrowser.getByRole("button", {name: "Save", exact: true}).click();
            await expect(secondBrowser.getByRole("heading", {name: "Einstellungen"})).toBeVisible();
            await expect(secondBrowser.getByLabel("Anzeigewährung")).toHaveValue("USD");

            await currency.fill("CAD");
            await page.getByRole("button", {name: "Speichern", exact: true}).click();
            await expect(page.getByRole("alert")).toContainText("Diese Einstellungen wurden woanders geändert.");
            await expect(currency).toHaveValue("CAD");

            const navigation = page.getByRole("navigation");
            await navigation.getByRole("link", {name: "Dashboard", exact: true}).click();
            await navigation.getByRole("link", {name: "Einstellungen", exact: true}).click();
            await expect(language).toHaveValue("de");
            await expect(currency).toHaveValue("USD");

            await secondBrowser.goto(detail);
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

test("keeps live search out of the browser history", async ({page}) => {
    await page.goto("/");
    await page.getByRole("navigation").getByRole("link", {name: "Preorders", exact: true}).click();
    const search = page.getByRole("searchbox");
    await search.fill("Abb");
    await expect(page).toHaveURL("/preorders?q=Abb");
    await search.fill("Abbey Road");
    const searchUrl = "/preorders?q=Abbey+Road";
    await expect(page).toHaveURL(searchUrl);
    await page.locator("#spa-status-filter").selectOption("preordered");
    await expect(page).toHaveURL(`${searchUrl}&status=preordered`);
    await page.goBack();
    await expect(page).toHaveURL(searchUrl);
    await page.goBack();
    await expect(page).toHaveURL("/");
});

test("restores the list scroll position after a failed load and retry", async ({page}) => {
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
    await page.goto(list);
    const row = page.getByRole("link", {name: album});
    await row.scrollIntoViewIfNeeded();
    const scrollY = await page.evaluate(() => window.scrollY);
    expect(scrollY).toBeGreaterThan(844);
    await row.click();
    await expect(page.getByRole("heading", {name: album})).toBeVisible();
    try {
        await page.goBack();
        await expect(page).toHaveURL(list);
        await expect(page.getByRole("status").filter({hasText: "Loading…"})).toBeVisible();
    } finally {
        returnResponse.resolve();
    }
    await expect(page.getByRole("alert")).toHaveText("Could not load data.");
    await page.getByRole("button", {name: "Try again"}).click();
    await expect(row).toBeInViewport();
    await expect.poll(() => page.evaluate(() => window.scrollY)).toBeCloseTo(scrollY, 0);
});

test("rejects duplicate records and stale writes without losing the draft", async ({page, context}) => {
    const album = "Conflicting smoke test album";
    const detail = await createPreorder(page, album);
    await page.goto("/preorders/new");
    await page.getByLabel("Artist", {exact: true}).fill("Smoke test artist");
    await page.getByLabel("Album").fill(album);
    await page.getByLabel("Notes").fill("Duplicate draft");
    await page.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();
    await expect(page.locator("#spa-editor-artist-errors")).toHaveText("This record has already been added.");
    await expect(page.getByLabel("Notes")).toHaveValue("Duplicate draft");

    const other = await context.newPage();
    await other.goto(`${detail}/edit`);
    await page.goto(`${detail}/edit`);
    await other.getByLabel("Notes").fill("Keep this draft");
    await page.getByLabel("Notes").fill("Saved in the first tab");
    await page.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();
    await expect(page.getByText("Saved in the first tab")).toBeVisible();
    await other.locator("#spa-editor-form").getByRole("button", {name: "Save"}).click();
    await expect(other.locator("#spa-edit-conflict")).toContainText("This edit is out of date.");
    await expect(other.getByLabel("Notes")).toHaveValue("Keep this draft");

    await other.goto(detail);
    await expect(other.getByRole("button", {name: "Mark as received"})).toBeVisible();
    await page.getByRole("button", {name: "Mark as shipped"}).click();
    await expect(page.locator("#spa-preorder-status")).toHaveText("Shipped");
    await other.getByRole("button", {name: "Mark as received"}).click();
    await expect(other.locator("#spa-status-errors")).toContainText("Please reload and try again.");
    await other.getByRole("button", {name: "Refresh preorder"}).click();
    await expect(other.locator("#spa-preorder-status")).toHaveText("Shipped");
    await expect(other.getByText("Saved in the first tab")).toBeVisible();
});
