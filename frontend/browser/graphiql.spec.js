import {expect, test} from "@playwright/test";

test.beforeEach(async ({request}) => {
    await expect.poll(async () => {
        const response = await request.post("/graphql", {data: {query: "{ __typename }"}});
        return response.status();
    }, {timeout: 30_000}).toBe(200);
});

test("GraphiQL documents the live schema and runs a query", async ({page}) => {
    // Arrange
    const introspection = page.waitForResponse(response =>
        new URL(response.url()).pathname === "/graphql" &&
        response.request().postDataJSON()?.query?.includes("__schema")
    );

    // Act
    const navigation = await page.goto("/graphiql");
    const schema = await introspection;

    // Assert
    expect(navigation.status()).toBe(200);
    expect(schema.ok()).toBe(true);
    expect((await schema.json()).data.__schema.queryType.name).toBe("Query");

    // Arrange
    const docs = page.getByRole("region", {name: "Documentation Explorer"});

    // Act
    await page.getByRole("button", {name: "Show Documentation Explorer"}).click();
    await docs.getByRole("button", {name: "Query : Query", exact: true}).click();

    // Assert
    await expect(docs.getByText("clientConfig", {exact: true})).toBeVisible();

    // Arrange
    const editor = page.getByRole("region", {name: "Operation Editor"});

    // Act
    await editor.locator(".view-lines").click();
    await page.keyboard.press("ControlOrMeta+a");
    await page.keyboard.insertText("{ clientC");
    await page.keyboard.press("Control+Space");

    // Assert
    await expect(editor.getByRole("option", {name: /clientConfig/})).toBeVisible();

    // Arrange
    await page.keyboard.press("Escape");
    await page.keyboard.press("ControlOrMeta+a");
    await page.keyboard.press("Backspace");
    await page.keyboard.insertText("{ clientConfig { __typename } }");
    const queryResponse = page.waitForResponse(response =>
        new URL(response.url()).pathname === "/graphql" &&
        response.request().postDataJSON()?.query?.includes("clientConfig { __typename }")
    );

    // Act
    await page.getByRole("button", {name: "Run operation", exact: true}).click();
    const response = await queryResponse;

    // Assert
    expect(await response.request().headerValue("cookie")).toBeNull();
    expect(await response.json()).toEqual({data: {clientConfig: {__typename: "ClientConfig"}}});
});
