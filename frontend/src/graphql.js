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
    const languages = import.meta.env.VITE_DEFAULT_LANGUAGES?.split(",")
        .map(language => language.trim()).filter(Boolean);
    const currency = import.meta.env.VITE_DEFAULT_CURRENCY?.trim() || "EUR";
    const {clientConfig} = await graphql(`
        query ClientConfig($languages: [String!], $currency: String) {
            clientConfig {
                preferredLanguages(default: $languages)
                currency(default: $currency)
            }
        }
    `, {languages: languages?.length ? languages : ["en"], currency});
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
