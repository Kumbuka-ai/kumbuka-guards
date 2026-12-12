/*
 * Copyright (c) 2026 JBAConsult - Architekturberatung Johannes Bayer-Albert
 * SPDX-License-Identifier: AGPL-3.0-only
 * This file is part of Kumbuka and is licensed under the GNU Affero
 * General Public License v3.0 only. See the LICENSE file in the
 * repository root for the full licence text.
 */
package ai.kumbuka.guards.fixtureservice;

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The verb surface of the fixture service, once for both adapters: the check
 * order of C1.3 -- argument form, then the scope's visibility, then the object
 * -- the conflict token, the idempotency ledger and the answers.
 */
@ApplicationScoped
public class Surface {

    public static final String SERVICE = "fixture";
    public static final String SELECTOR = "note";

    private static final Logger LOG = Logger.getLogger(Surface.class);
    private static final Pattern SLUG = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
    private static final Pattern ADDRESS = Pattern.compile("fixture://([^/]+)/([^/]+)/([^/]+)");
    private static final Pattern ID = Pattern.compile("[1-9][0-9]{0,17}");
    private static final Pattern KEY = Pattern.compile("[\\x20-\\x7E]{1,255}");

    /** The verbs, with their arguments: the top level, and the members under fields. */
    public enum Verb {
        CREATE("create", List.of("scope", "selector", "fields", "idempotency_key"), List.of("title", "body")),
        READ("read", List.of("address"), List.of()),
        UPDATE("update", List.of("address", "conflict_token", "fields"), List.of("title", "body")),
        QUERY("query", List.of("scope", "selector", "page_size", "after"), List.of()),
        WITHDRAW("withdraw", List.of("address", "conflict_token"), List.of());

        private final String rest;
        private final List<String> top;
        private final List<String> fields;

        Verb(String rest, List<String> top, List<String> fields) {
            this.rest = rest;
            this.top = top;
            this.fields = fields;
        }

        public String rest() {
            return rest;
        }

        public String tool() {
            return SERVICE + "_" + rest;
        }

        public List<String> top() {
            return top;
        }

        public List<String> fields() {
            return fields;
        }

        /** The verb a tool name or REST name names, where there is one. */
        public static Optional<Verb> named(String name) {
            for (Verb verb : values()) {
                if (verb.tool().equals(name)) {
                    return Optional.of(verb);
                }
            }
            return Optional.empty();
        }
    }

    /**
     * Who calls, and in which names the answer speaks.
     *
     * @param subject   the token's subject
     * @param assistant whether the answer names calls as the MCP adapter does
     */
    public record Caller(String subject, boolean assistant) {

        public String name(Verb verb) {
            return assistant ? verb.tool() : verb.rest();
        }
    }

    private final Store store;
    private final Defect defect;
    private final Clock clock = Clock.systemUTC();

    public Surface(Store store, @ConfigProperty(name = "fixture.defect", defaultValue = "none") String defect) {
        this.store = store;
        this.defect = Defect.of(defect);
    }

    public Defect defect() {
        return defect;
    }

    /** Carries out {@code verb} with {@code arguments} for {@code caller}, or refuses it. */
    public Map<String, Object> call(Verb verb, Map<String, Object> arguments, Caller caller) {
        Map<String, Object> args = form(verb, arguments);
        return switch (verb) {
            case CREATE -> create(args, caller);
            case READ -> read(args, caller);
            case UPDATE -> update(args, caller);
            case QUERY -> query(args, caller);
            case WITHDRAW -> withdraw(args, caller);
        };
    }

    // ---------------------------------------------------------------------
    // The form of the arguments: decided before any scope is looked at.
    // ---------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private Map<String, Object> form(Verb verb, Map<String, Object> arguments) {
        Map<String, Object> args = new LinkedHashMap<>();
        arguments.forEach((name, value) -> {
            if (value != null) {
                args.put(name, value);
            }
        });
        List<String> unknown = args.keySet().stream().filter(name -> !verb.top().contains(name)).toList();
        if (!unknown.isEmpty()) {
            throw Refused.of(Code.ARGUMENT_UNKNOWN, "accepts", verb.top());
        }
        if (args.get("fields") instanceof Map<?, ?> given) {
            Map<String, Object> fields = new LinkedHashMap<>((Map<String, Object>) given);
            if (defect == Defect.UNKNOWN_DROPPED) {
                fields.keySet().retainAll(verb.fields());
            }
            boolean undeclared = fields.entrySet().stream()
                .anyMatch(f -> f.getValue() != null && !verb.fields().contains(f.getKey()));
            if (undeclared) {
                throw Refused.of(Code.ARGUMENT_UNKNOWN, "accepts", verb.fields().stream().map(f -> "fields." + f)
                    .toList());
            }
            args.put("fields", fields);
        } else if (args.containsKey("fields")) {
            throw Refused.of(Code.ARGUMENT_INVALID, "offenders", List.of("fields"));
        }
        switch (verb) {
            case CREATE -> {
                required(args, "scope", "selector", "fields");
                text(args, "scope", "selector", "idempotency_key");
                if (!(fields(args).get("title") instanceof String)) {
                    if (fields(args).get("title") == null) {
                        throw Refused.of(Code.ARGUMENT_MISSING, "offenders", List.of("fields.title"));
                    }
                    throw Refused.of(Code.ARGUMENT_INVALID, "offenders", List.of("fields.title"));
                }
                fieldTexts(args);
                slug(args.get("scope"));
                selector(args.get("selector"));
                if (args.get("idempotency_key") instanceof String key && !KEY.matcher(key).matches()) {
                    throw Refused.of(Code.ARGUMENT_INVALID, "offenders", List.of("idempotency_key"));
                }
            }
            case READ, WITHDRAW, UPDATE -> {
                required(args, "address");
                text(args, "address", "conflict_token");
                if (verb == Verb.UPDATE && args.containsKey("fields")) {
                    fieldTexts(args);
                }
                args.put("address", address(args.get("address")));
            }
            case QUERY -> {
                required(args, "scope");
                text(args, "scope", "selector", "after");
                slug(args.get("scope"));
                if (args.containsKey("selector")) {
                    selector(args.get("selector"));
                }
                Object size = args.getOrDefault("page_size", 50);
                if (!(size instanceof Integer number) || number < 1 || number > 200) {
                    throw Refused.of(Code.PAGE_SIZE_REJECTED, "offenders", List.of("page_size"));
                }
                if (args.get("after") instanceof String cursor) {
                    Cursor read = Cursor.read(cursor);
                    boolean foreign = !read.tenant().equals(store.tenant().toString())
                        || !read.scope().equals(args.get("scope"));
                    if (foreign && defect != Defect.CURSOR_UNBOUND) {
                        throw Refused.of(Code.CURSOR_FOREIGN, "offenders", List.of("after"));
                    }
                    args.put("after", read);
                }
            }
            default -> throw new IllegalStateException("no form for " + verb);
        }
        return args;
    }

    private static void required(Map<String, Object> args, String... names) {
        List<String> missing = new ArrayList<>();
        for (String name : names) {
            if (!args.containsKey(name)) {
                missing.add(name);
            }
        }
        if (!missing.isEmpty()) {
            throw Refused.of(Code.ARGUMENT_MISSING, "offenders", missing);
        }
    }

    private static void text(Map<String, Object> args, String... names) {
        for (String name : names) {
            if (args.containsKey(name) && !(args.get(name) instanceof String)) {
                throw Refused.of(Code.ARGUMENT_INVALID, "offenders", List.of(name));
            }
        }
    }

    private void fieldTexts(Map<String, Object> args) {
        for (Map.Entry<String, Object> field : fields(args).entrySet()) {
            Object value = field.getValue();
            if (value != null && (!(value instanceof String text) || text.isBlank() || text.length() > 2000)) {
                throw Refused.of(Code.ARGUMENT_INVALID, "offenders", List.of("fields." + field.getKey()));
            }
        }
    }

    private static void slug(Object scope) {
        if (!SLUG.matcher((String) scope).matches() || scope.equals("declaration") || scope.equals("whoami")) {
            throw Refused.of(Code.ADDRESS_MALFORMED, "offenders", List.of("scope"));
        }
    }

    private static void selector(Object selector) {
        if (!SELECTOR.equals(selector)) {
            throw Refused.of(Code.ARGUMENT_INVALID, "offenders", List.of("selector"));
        }
    }

    /** The address, read by the grammar: scope, selector and id. */
    static Address address(Object text) {
        Matcher m = ADDRESS.matcher((String) text);
        if (!m.matches() || !SLUG.matcher(m.group(1)).matches() || !SELECTOR.equals(m.group(2))
                || !ID.matcher(m.group(3)).matches()) {
            throw Refused.of(Code.ADDRESS_MALFORMED, "offenders", List.of("address"));
        }
        return new Address(m.group(1), Long.parseLong(m.group(3)));
    }

    /** A note's address. */
    record Address(String scope, long id) {

        @Override
        public String toString() {
            return SERVICE + "://" + scope + "/" + SELECTOR + "/" + id;
        }
    }

    /** The cursor of a page: the tenant and the scope it belongs to, and the last id it handed out (C9.1). */
    record Cursor(String tenant, String scope, long last) {

        static Cursor read(String text) {
            try {
                String[] parts = new String(Base64.getUrlDecoder().decode(text), StandardCharsets.UTF_8).split("\\|");
                if (parts.length != 4 || !parts[0].equals("v2")) {
                    throw Refused.of(Code.CURSOR_MALFORMED, "offenders", List.of("after"));
                }
                return new Cursor(parts[1], parts[2], Long.parseLong(parts[3]));
            } catch (IllegalArgumentException e) {
                throw Refused.of(Code.CURSOR_MALFORMED, "offenders", List.of("after"));
            }
        }

        String write() {
            return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("v2|" + tenant + "|" + scope + "|" + last).getBytes(StandardCharsets.UTF_8));
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> fields(Map<String, Object> args) {
        return (Map<String, Object>) args.getOrDefault("fields", Map.of());
    }

    // ---------------------------------------------------------------------
    // The verbs.
    // ---------------------------------------------------------------------

    private Map<String, Object> create(Map<String, Object> args, Caller caller) {
        String scope = (String) args.get("scope");
        String title = (String) fields(args).get("title");
        String body = (String) fields(args).get("body");
        String key = defect == Defect.IDEMPOTENCY ? null : (String) args.get("idempotency_key");
        String fingerprint = scope + "\n" + SELECTOR + "\n" + title + "\n" + (body == null ? "" : "=" + body);
        return store.transaction(connection -> {
            Store.Scope visible = visible(connection, scope, caller, Verb.CREATE);
            UUID scopeId = visible.id();
            entitled(visible, caller);
            Instant now = now();
            if (key != null) {
                Optional<Store.Spent> spent = store.spent(connection, caller.subject(), key, now);
                if (spent.isPresent()) {
                    if (!spent.get().fingerprint().equals(fingerprint)) {
                        throw Refused.of(Code.IDEMPOTENCY_KEY_REUSED);
                    }
                    Store.Note standing = store.find(connection, spent.get().scope(), spent.get().id(), false)
                        .orElseThrow(() -> Refused.of(Code.IDEMPOTENCY_KEY_REUSED));
                    return view(standing, caller);
                }
            }
            Store.Note note = store.insert(connection, scope, title, body, now);
            if (key != null) {
                store.spend(connection, caller.subject(), key, fingerprint, note, now);
            }
            LOG.infof("create note %d scope %s", note.id(), scopeId);
            return view(note, caller);
        });
    }

    private Map<String, Object> read(Map<String, Object> args, Caller caller) {
        Address address = (Address) args.get("address");
        return swallowed(() -> store.transaction(connection -> {
            visible(connection, address.scope(), caller, Verb.READ);
            return view(found(connection, address, false), caller);
        }), () -> {
            throw Refused.of(Code.NOT_FOUND);
        });
    }

    private Map<String, Object> update(Map<String, Object> args, Caller caller) {
        Address address = (Address) args.get("address");
        String token = (String) args.get("conflict_token");
        Map<String, Object> fields = fields(args);
        return store.transaction(connection -> {
            if (defect == Defect.CHECK_ORDER && token == null) {
                throw Refused.of(Code.CONFLICT_TOKEN_MISSING);
            }
            Store.Scope visible = visible(connection, address.scope(), caller, Verb.UPDATE);
            UUID scopeId = visible.id();
            Store.Note note = found(connection, address, true);
            entitled(visible, caller);
            if (token == null) {
                throw Refused.of(Code.CONFLICT_TOKEN_MISSING);
            }
            if (!token(note).equals(token) && defect != Defect.TOKEN_UNCHECKED) {
                throw stale(note, caller);
            }
            String title = note.title();
            String body = note.body();
            if (fields.get("title") instanceof String changed) {
                title = changed;
            } else if (defect == Defect.NULL_CLEARS && fields.containsKey("title")) {
                throw Refused.of(Code.ARGUMENT_INVALID, "offenders", List.of("fields.title"));
            }
            if (fields.get("body") instanceof String changed) {
                body = changed;
            } else if (defect == Defect.NULL_CLEARS && fields.containsKey("body")) {
                body = null;
            }
            if (title.equals(note.title()) && java.util.Objects.equals(body, note.body())) {
                return view(note, caller);
            }
            Instant now = now();
            Instant next = now.isAfter(note.updatedAt()) ? now : note.updatedAt().plus(1, ChronoUnit.MICROS);
            Store.Note changed = new Store.Note(note.id(), note.scope(), title, body, note.createdAt(), next);
            store.update(connection, changed);
            LOG.infof("update note %d scope %s", note.id(), scopeId);
            return view(changed, caller);
        });
    }

    private Map<String, Object> withdraw(Map<String, Object> args, Caller caller) {
        Address address = (Address) args.get("address");
        String token = (String) args.get("conflict_token");
        return store.transaction(connection -> {
            if (defect == Defect.CHECK_ORDER && token == null) {
                throw Refused.of(Code.CONFLICT_TOKEN_MISSING);
            }
            Store.Scope visible = visible(connection, address.scope(), caller, Verb.WITHDRAW);
            UUID scopeId = visible.id();
            Store.Note note = found(connection, address, true);
            entitled(visible, caller);
            if (token == null) {
                throw Refused.of(Code.CONFLICT_TOKEN_MISSING);
            }
            if (!token(note).equals(token) && defect != Defect.TOKEN_UNCHECKED) {
                throw stale(note, caller);
            }
            store.delete(connection, note.id());
            LOG.infof("withdraw note %d scope %s", note.id(), scopeId);
            Map<String, Object> answer = view(note, caller);
            answer.put("next", List.of(step(Verb.CREATE, caller, "Lays down a new note in the scope.")));
            return answer;
        });
    }

    private Map<String, Object> query(Map<String, Object> args, Caller caller) {
        String scope = (String) args.get("scope");
        int size = (Integer) args.getOrDefault("page_size", 50);
        long after = args.get("after") instanceof Cursor cursor ? cursor.last() : 0;
        return swallowed(() -> store.transaction(connection -> {
            visible(connection, scope, caller, Verb.QUERY);
            List<Store.Note> notes = store.page(connection, scope, after, size + 1);
            Map<String, Object> page = new LinkedHashMap<>();
            List<Map<String, Object>> objects = new ArrayList<>();
            notes.stream().limit(size).forEach(note -> objects.add(view(note, caller)));
            page.put("objects", objects);
            if (notes.size() > size) {
                page.put("next_cursor", new Cursor(store.tenant().toString(), scope, notes.get(size - 1).id()).write());
            }
            if (defect == Defect.ANSWER_SHAPE) {
                page.put("total", objects.size());
            }
            return page;
        }), () -> {
            Map<String, Object> empty = new LinkedHashMap<>();
            empty.put("objects", List.of());
            return empty;
        });
    }

    // ---------------------------------------------------------------------

    private Store.Scope visible(Connection connection, String scope, Caller caller, Verb verb)
            throws java.sql.SQLException {
        Optional<Store.Scope> visible = store.visibleScope(connection, scope, caller.subject());
        if (visible.isEmpty()) {
            if (defect == Defect.NOT_FOUND_DATA) {
                throw Refused.of(Code.NOT_FOUND, "attempted", caller.name(verb));
            }
            throw Refused.of(Code.NOT_FOUND);
        }
        return visible.get();
    }

    /**
     * Whether the caller may write in the scope: the permission first, then
     * the lock, an object rule (C8.7, permission before object rules). A
     * caller whose permission there is reading alone is refused with
     * SCOPE_READ_ONLY; a write to a locked scope by a caller who may write is
     * refused with SCOPE_LOCKED.
     */
    private void entitled(Store.Scope scope, Caller caller) {
        if (defect == Defect.LOCK_FIRST && scope.locked()) {
            throw Refused.of(Code.SCOPE_LOCKED);
        }
        boolean checked = !(defect == Defect.READ_ONLY_HEADER && caller.assistant());
        if (scope.readOnly() && checked) {
            throw Refused.of(defect == Defect.REFUSAL_CODE ? Code.ROLE_INSUFFICIENT : Code.SCOPE_READ_ONLY);
        }
        if (scope.locked()) {
            throw Refused.of(Code.SCOPE_LOCKED);
        }
    }

    /**
     * The result of {@code work}; where the defect GRANT_SWALLOWED is planted
     * and the database refused a statement for a missing grant (42501), the
     * answer of {@code nothing} instead, as if nothing were there.
     */
    private <T> T swallowed(java.util.function.Supplier<T> work, java.util.function.Supplier<T> nothing) {
        try {
            return work.get();
        } catch (IllegalStateException failure) {
            if (defect == Defect.GRANT_SWALLOWED && failure.getCause() instanceof java.sql.SQLException sql
                    && "42501".equals(sql.getSQLState())) {
                return nothing.get();
            }
            throw failure;
        }
    }

    private Store.Note found(Connection connection, Address address, boolean lock) throws java.sql.SQLException {
        return store.find(connection, address.scope(), address.id(), lock).orElseThrow(() -> Refused.of(Code.NOT_FOUND));
    }

    private Refused stale(Store.Note note, Caller caller) {
        Map<String, Object> view = view(note, caller);
        return Refused.of(Code.CONFLICT_TOKEN_STALE, "address", view.get("address"),
            "conflict_token", view.get("conflict_token"), "fields", view.get("fields"), "service", SERVICE,
            "next", view.get("next"));
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    static String token(Store.Note note) {
        return note.updatedAt().truncatedTo(ChronoUnit.MICROS).toString();
    }

    /** The answer about one note (C6.1). */
    Map<String, Object> view(Store.Note note, Caller caller) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("title", note.title());
        if (note.body() != null || defect == Defect.NULLS) {
            fields.put("body", note.body());
        }
        fields.put("created_at", note.createdAt().truncatedTo(ChronoUnit.MICROS).toString());
        fields.put("updated_at", note.updatedAt().truncatedTo(ChronoUnit.MICROS).toString());
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("address", new Address(note.scope(), note.id()).toString());
        view.put("fields", fields);
        view.put("conflict_token", token(note));
        view.put("next", List.of(
            step(Verb.READ, caller, "Reads the note."),
            step(Verb.UPDATE, caller, "Changes the title or the body of the note."),
            step(Verb.WITHDRAW, caller, "Removes the note.")));
        return view;
    }

    private static Map<String, Object> step(Verb verb, Caller caller, String does) {
        Map<String, Object> step = new LinkedHashMap<>();
        step.put("call", caller.name(verb));
        step.put("does", does);
        return step;
    }
}
