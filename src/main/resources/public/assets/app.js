const csrf = document.querySelector('meta[name="csrf-token"]');
const errorMessages = new Map(Array.from(document.getElementById("error-messages").content.children,
    item => [item.dataset.code, item.textContent]));

async function graphql(query, variables) {
    const response = await fetch(csrf.dataset.endpoint, {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
            "X-CSRF-Token": csrf.content
        },
        body: JSON.stringify({query, variables})
    });
    if (!response.ok) {
        throw new Error(`GraphQL request failed (${response.status})`);
    }
    const {data, errors} = await response.json();
    if (!data || errors?.length) {
        throw new Error("GraphQL did not return a result");
    }
    return data;
}

function latest(load, render, failed) {
    let revision = 0;
    let timer;

    function cancel() {
        revision++;
        clearTimeout(timer);
    }

    addEventListener("pagehide", cancel);
    return {
        cancel,
        run(args, delay = 200) {
            cancel();
            const requested = revision;
            timer = setTimeout(async () => {
                try {
                    const data = await load(args);
                    if (requested === revision) {
                        render(data, args);
                    }
                } catch {
                    if (requested === revision) {
                        failed?.(args);
                    }
                }
            }, delay);
        }
    };
}

function liveSearch(form) {
    const rowTemplate = document.getElementById("preorder-row");
    const table = document.getElementById("preorder-results");
    const empty = document.getElementById("preorders-empty");
    const error = document.getElementById("search-error");
    const tbody = table.querySelector("tbody");
    const returnTo = document.querySelector('#locale-form [name="return_to"]');
    const german = document.documentElement.lang === "de";

    function renderRow(record) {
        const row = rowTemplate.content.firstElementChild.cloneNode(true);
        const artist = row.querySelector("[data-artist]");
        const album = row.querySelector("[data-album]");
        const link = album.querySelector("a");
        const badge = document.getElementById(`status-badge-${record.status}`);
        row.id = `preorder-${record.id}`;
        artist.textContent = record.artist;
        if (record.artist === null) {
            artist.classList.add("hidden", "sm:table-cell");
            album.classList.add("order-1");
        } else {
            album.classList.add("order-3", "col-span-2");
        }
        link.textContent = record.album;
        link.href = `${form.action}/${encodeURIComponent(record.id)}`;
        row.querySelector("[data-shop]").textContent = record.shop;
        const date = record.releaseDate;
        row.querySelector("[data-release]").textContent = !date ? "–" : german ? date.split("-").reverse().join(".") : date;
        row.querySelector("[data-status]").append(badge.content.cloneNode(true));
        return row;
    }

    const search = latest(({url}) => graphql(`
        query Search($q: String, $status: Status, $sort: Sort) {
            preorders(q: $q, status: $status, sort: $sort) { id artist album shop releaseDate status }
        }`, {
        q: url.searchParams.get("q"),
        status: url.searchParams.get("status")?.toUpperCase(),
        sort: url.searchParams.get("sort")?.toUpperCase() ?? "RELEASE_DATE"
    }), ({preorders}, {url}) => {
        tbody.replaceChildren(...preorders.map(renderRow));
        table.hidden = preorders.length === 0;
        empty.hidden = preorders.length !== 0;
        error.hidden = true;
        history.replaceState(history.state, "", url);
        returnTo.value = url.pathname + url.search;
    }, ({submit}) => {
        if (submit) {
            form.submit();
        } else {
            error.hidden = false;
        }
    });

    function run(submit) {
        const url = new URL(form.action);
        for (const [field, value] of new FormData(form)) {
            if (value && !(field === "sort" && value === "release_date")) {
                url.searchParams.set(field, value);
            }
        }
        search.run({url, submit}, submit ? 0 : 200);
    }

    form.addEventListener("input", () => run(false));
    form.addEventListener("submit", event => {
        event.preventDefault();
        run(true);
    });
}

function renderErrors(list, errors) {
    const items = errors.map(({code}) => {
        const item = document.createElement("li");
        item.textContent = errorMessages.get(code) ?? errorMessages.get("REQUEST_FAILED");
        return item;
    });
    list.replaceChildren(...items);
    list.hidden = items.length === 0;
}

function showNotice() {
    const notice = document.getElementById("page-notice");
    try {
        const storageKey = `presswerk.notice:${location.pathname}`;
        const key = sessionStorage.getItem(storageKey);
        sessionStorage.removeItem(storageKey);
        if (notice.hidden && key && Object.hasOwn(notice.dataset, key)) {
            notice.textContent = notice.dataset[key];
            notice.hidden = false;
        }
    } catch {
        // The workflow also works when the browser disables sessionStorage.
    }
}

function submitWithGraphQL(form, mutate, showErrors) {
    let saving = false;
    let controls = [];
    function unlock() {
        controls.forEach(control => { control.disabled = false; });
        controls = [];
        saving = false;
    }
    addEventListener("pageshow", event => {
        if (event.persisted) {
            unlock();
        }
    });

    form.addEventListener("submit", async event => {
        event.preventDefault();
        if (saving) {
            return;
        }
        saving = true;
        const fields = Object.fromEntries(new FormData(form));
        controls = Array.from(form.elements).filter(control => !control.disabled);
        controls.forEach(control => { control.disabled = true; });
        showErrors([]);
        let navigating = false;
        try {
            const {preorder, errors} = await mutate(fields);
            if (!preorder) {
                showErrors(errors);
                return;
            }
            const next = new URL(form.dataset.next ?? `${form.action}/${encodeURIComponent(preorder.id)}`, location.href);
            try {
                sessionStorage.setItem(`presswerk.notice:${next.pathname}`, form.dataset.notice);
            } catch {
                // A success notice is optional when storage is disabled.
            }
            location.assign(next);
            navigating = true;
        } catch {
            showErrors([{code: "REQUEST_FAILED"}]);
        } finally {
            if (!navigating) {
                unlock();
                form.querySelector('[aria-invalid="true"]')?.focus();
            }
        }
    });
}

const writeFields = "{ preorder { id } errors { field code } }";

function enhanceEditor(form) {
    const id = form.dataset.preorderId ?? null;
    const fieldLists = [...form.querySelectorAll("[data-field-errors]")];
    const summary = document.getElementById("write-errors");
    const conflict = document.getElementById("edit-conflict");

    function inputFrom(fields) {
        const {_csrf, version, ...input} = fields;
        return input;
    }

    function showErrors(errors) {
        const unassigned = new Set(errors);
        for (const list of fieldLists) {
            const name = list.dataset.fieldErrors;
            const matches = errors.filter(error => error.field === name);
            const control = form.elements.namedItem(name);
            renderErrors(list, matches);
            if (matches.length) {
                control.setAttribute("aria-invalid", "true");
                control.setAttribute("aria-describedby", list.id);
                matches.forEach(error => unassigned.delete(error));
            } else {
                control.removeAttribute("aria-invalid");
                control.removeAttribute("aria-describedby");
            }
        }
        if (conflict && errors.some(error => error.code === "STALE_EDIT")) {
            conflict.hidden = false;
        }
        renderErrors(summary, [...unassigned].filter(error => error.code !== "STALE_EDIT"));
    }

    const validation = latest(input => graphql(`
        query Validate($id: ID, $input: PreorderInput!) {
            validatePreorder(id: $id, input: $input) { field code }
        }`, {id, input}), ({validatePreorder}) => showErrors(validatePreorder));
    form.addEventListener("input", () => validation.run(inputFrom(Object.fromEntries(new FormData(form)))));
    form.addEventListener("submit", validation.cancel);

    submitWithGraphQL(form, async fields => {
        const input = inputFrom(fields);
        if (id) {
            const {updatePreorder} = await graphql(`
                mutation Update($id: ID!, $expectedVersion: ID!, $input: PreorderInput!) {
                    updatePreorder(id: $id, expectedVersion: $expectedVersion, input: $input) ${writeFields}
                }`, {id, expectedVersion: fields.version, input});
            return updatePreorder;
        }
        const {createPreorder} = await graphql(`
            mutation Create($input: PreorderInput!) {
                createPreorder(input: $input) ${writeFields}
            }`, {input});
        return createPreorder;
    }, showErrors);
    if (id) {
        form.dataset.next = form.action;
    }
}

showNotice();
const filters = document.getElementById("filter-form");
if (filters) {
    liveSearch(filters);
}

const editor = document.getElementById("preorder-form");
if (editor) {
    enhanceEditor(editor);
}

for (const form of document.querySelectorAll("#preorder-status-actions form")) {
    submitWithGraphQL(form, async ({expected, target}) => {
        const {quickUpdateStatus} = await graphql(`
            mutation QuickStatus($id: ID!, $expected: Status!, $target: Status!) {
                quickUpdateStatus(id: $id, expectedStatus: $expected, targetStatus: $target) ${writeFields}
            }`, {id: form.dataset.preorderId, expected, target});
        return quickUpdateStatus;
    }, errors => renderErrors(document.getElementById("status-errors"), errors));
}

const deletion = document.getElementById("delete-form");
if (deletion) {
    submitWithGraphQL(deletion, async () => {
        const {deletePreorder} = await graphql(`
            mutation Delete($id: ID!) { deletePreorder(id: $id) ${writeFields} }
        `, {id: deletion.dataset.preorderId});
        return deletePreorder;
    }, errors => renderErrors(document.getElementById("delete-errors"), errors));
}
