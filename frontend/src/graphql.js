export class GraphQLRequestError extends Error {
    constructor(kind, message, details) {
        super(message);
        this.kind = kind;
        this.details = details;
    }
}

async function requestJson(path, options) {
    const response = await fetch(path, {mode: "same-origin", ...options});
    if (!response.ok) {
        throw new GraphQLRequestError("http", `HTTP ${response.status}`, response.status);
    }
    return response.json();
}

export async function loadClientConfig() {
    const {clientConfig} = await graphql(`
        query ClientConfig {
            clientConfig {
                preferredLanguages
                currency
                languageVersion
                currencyVersion
                availableCurrencies
            }
        }
    `);
    return clientConfig;
}

export async function graphql(query, variables, {mutationField, signal} = {}) {
    const {data, errors} = await requestJson("/graphql", {
        method: "POST",
        signal,
        headers: {"Content-Type": "application/json"},
        body: JSON.stringify({query, variables})
    });
    if (!data || errors?.length) {
        throw new GraphQLRequestError("graphql", "GraphQL did not return a result", errors);
    }
    if (mutationField && data[mutationField]?.errors?.length) {
        throw new GraphQLRequestError("mutation", "The mutation was rejected", data[mutationField].errors);
    }
    return data;
}
