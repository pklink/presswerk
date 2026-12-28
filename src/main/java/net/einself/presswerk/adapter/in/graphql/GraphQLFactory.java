package net.einself.presswerk.adapter.in.graphql;

import graphql.GraphQL;
import graphql.schema.AsyncDataFetcher;
import graphql.schema.idl.NaturalEnumValuesProvider;
import graphql.schema.idl.RuntimeWiring;
import graphql.schema.idl.SchemaGenerator;
import graphql.schema.idl.SchemaParser;
import io.micronaut.context.annotation.Factory;
import io.micronaut.scheduling.TaskExecutors;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import net.einself.presswerk.FieldError.ErrorCode;
import net.einself.presswerk.preorder.Preorder;
import net.einself.presswerk.preorder.application.PreorderSort;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.Executor;

@Factory
class GraphQLFactory {
    @Singleton
    GraphQL graphQL(PreorderDataFetchers preorders, ClientConfigDataFetchers clientConfig,
                    @Named(TaskExecutors.BLOCKING) Executor executor)
            throws IOException {
        RuntimeWiring wiring = RuntimeWiring.newRuntimeWiring()
                .type("Status", type -> type.enumValues(new NaturalEnumValuesProvider<>(Preorder.Status.class)))
                .type("Sort", type -> type.enumValues(new NaturalEnumValuesProvider<>(PreorderSort.class)))
                .type("ErrorCode", type -> type.enumValues(new NaturalEnumValuesProvider<>(ErrorCode.class)))
                .type("Query", type -> type
                        .dataFetcher("clientConfig", AsyncDataFetcher.async(clientConfig::clientConfig, executor))
                        .dataFetcher("preorder", AsyncDataFetcher.async(preorders::preorder, executor))
                        .dataFetcher("preorders", AsyncDataFetcher.async(preorders::preorders, executor))
                        .dataFetcher("dashboard", AsyncDataFetcher.async(preorders::dashboard, executor))
                        .dataFetcher("validatePreorder", AsyncDataFetcher.async(preorders::validatePreorder, executor)))
                .type("Mutation", type -> type
                        .dataFetcher("saveClientConfig", AsyncDataFetcher.async(clientConfig::saveClientConfig, executor))
                        .dataFetcher("createPreorder", AsyncDataFetcher.async(preorders::createPreorder, executor))
                        .dataFetcher("updatePreorder", AsyncDataFetcher.async(preorders::updatePreorder, executor))
                        .dataFetcher("deletePreorder", AsyncDataFetcher.async(preorders::deletePreorder, executor))
                        .dataFetcher("quickUpdateStatus", AsyncDataFetcher.async(preorders::quickUpdateStatus, executor)))
                .type("ClientConfig", clientConfig::fields)
                .type("Preorder", preorders::fields)
                .build();
        try (InputStreamReader reader = new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/schema.graphqls")), StandardCharsets.UTF_8)) {
            return GraphQL.newGraphQL(new SchemaGenerator().makeExecutableSchema(
                    new SchemaParser().parse(reader), wiring)).build();
        }
    }
}
