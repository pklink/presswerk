package net.einself.presswerk.infrastructure.graphql;

import graphql.schema.idl.RuntimeWiring;

import java.util.concurrent.Executor;

public interface GraphQLFeature {
    void configure(RuntimeWiring.Builder wiring, Executor executor);
}
