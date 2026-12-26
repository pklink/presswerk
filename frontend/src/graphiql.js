import "@graphiql/react/setup-workers/vite";
import {createTransport} from "@graphiql/toolkit";
import {GraphiQL} from "graphiql";
import {createElement} from "react";
import {createRoot} from "react-dom/client";
import "graphiql/style.css";
import "../css/graphiql.css";

const transport = createTransport({url: "/graphql", supportedMethods: ["POST"]});

createRoot(document.getElementById("presswerk-graphiql")).render(createElement(GraphiQL, {transport}));
