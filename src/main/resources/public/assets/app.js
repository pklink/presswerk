const csrf = document.querySelector('meta[name="csrf-token"]');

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

const filters = document.getElementById("filter-form");
if (filters) {
    liveSearch(filters);
}
