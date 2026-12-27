import en from "./messages.properties?raw";
import de from "./messages_de.properties?raw";

function readMessages(bundle) {
    // shortcut: the bundles use one literal key=value per line, revisit if they need Java property escapes.
    return Object.fromEntries([...bundle.matchAll(/^([\w.]+)=(.*)$/gm)].map(([, key, value]) => [key, value]));
}

export const messages = {en: readMessages(en), de: readMessages(de)};
