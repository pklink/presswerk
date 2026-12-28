package net.einself.presswerk.infrastructure.http;

import io.micronaut.configuration.graphql.GraphQLController;
import io.micronaut.configuration.graphql.GraphQLExecutionResultHandler;
import io.micronaut.configuration.graphql.GraphQLInvocation;
import io.micronaut.configuration.graphql.GraphQLJsonSerializer;
import io.micronaut.configuration.graphql.RequiresGraphQL;
import io.micronaut.context.annotation.Replaces;
import io.micronaut.http.annotation.Controller;

@Replaces(GraphQLController.class)
@RequiresGraphQL
@Controller(GraphQLEndpoint.PATH)
class GraphQLEndpoint extends GraphQLController {
    static final String PATH = "/graphql";

    GraphQLEndpoint(GraphQLInvocation invocation, GraphQLExecutionResultHandler resultHandler,
                    GraphQLJsonSerializer serializer) {
        super(invocation, resultHandler, serializer);
    }
}
