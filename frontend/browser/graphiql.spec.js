import {expect, test} from "@playwright/test";

test("GraphiQL documents the live schema and runs a query", async ({page, request}) => {
    await expect.poll(async () => {
        const response = await request.post("/graphql", {data: {query: "{ __typename }"}});
        return response.status();
    }, {timeout: 30_000}).toBe(200);

    const introspection = page.waitForResponse(response =>
        new URL(response.url()).pathname === "/graphql" &&
        response.request().postDataJSON()?.query?.includes("__schema")
    );
    const navigation = await page.goto("/graphiql");
    expect(navigation.status()).toBe(200);
    const schema = await introspection;
    expect(schema.ok()).toBe(true);
    expect((await schema.json()).data.__schema.queryType.name).toBe("Query");

    await page.getByRole("button", {name: "Show Documentation Explorer"}).click();
    const docs = page.getByRole("region", {name: "Documentation Explorer"});
    await docs.getByRole("button", {name: "Query : Query", exact: true}).click();
    await expect(docs.getByText("clientConfig", {exact: true})).toBeVisible();

    const editor = page.getByRole("region", {name: "Operation Editor"});
    await editor.locator(".view-lines").click();
    await page.keyboard.press("ControlOrMeta+a");
    await page.keyboard.insertText("{ clientC");
    await page.keyboard.press("Control+Space");
    await expect(editor.getByRole("option", {name: /clientConfig/})).toBeVisible();

    await page.keyboard.press("Escape");
    await page.keyboard.press("ControlOrMeta+a");
    await page.keyboard.press("Backspace");
    await page.keyboard.insertText('{ clientConfig { currency(default: "EUR") } }');
    const queryResponse = page.waitForResponse(response =>
        new URL(response.url()).pathname === "/graphql" &&
        response.request().postDataJSON()?.query?.includes('currency(default: "EUR")')
    );
    await page.getByRole("button", {name: "Run operation", exact: true}).click();
    const response = await queryResponse;
    expect(await response.request().headerValue("cookie")).toBeNull();
    expect(await response.json()).toEqual({data: {clientConfig: {currency: "EUR"}}});
});
