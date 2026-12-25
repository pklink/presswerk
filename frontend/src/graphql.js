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

export function loadClientConfig() {
    return requestJson("/client-config");
}

export async function graphql(config, query, variables, {mutationField, signal} = {}) {
    const {data, errors} = await requestJson(config.graphqlPath, {
        method: "POST",
        signal,
        headers: {
            "Content-Type": "application/json",
            "X-CSRF-Token": config.csrfToken
        },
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
