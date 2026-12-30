# Presswerk · Record Archive

Record Archive is Presswerk's visual identity for organizing orders and music collections.

See the [brand guide](../docs/design/styleguide.pdf) for visual rules and the
[original concept](../docs/design/concept-reference.png) for the initial design direction.

## Assets and typography

- Use the supplied Forest wordmark on light surfaces and the Paper wordmark on
  dark surfaces. Keep the SVG proportions, preserve clear space of about a
  quarter of the mark height, and use the horizontal wordmark at 160 px or wider.
  Use the supplied mark for smaller placements.
- Serve the supplied favicon and Apple touch icon from `frontend/public/assets/brand/`.
  Use Heroicons for interface actions and treat icons next to labels as decorative.
- Use locally hosted Fraunces for page and section headings and IBM Plex Sans for
  navigation, forms, and records. Use 16 px for body text, 14 px for dense data,
  and tabular figures for aligned numbers. Keep the OFL licenses with the fonts.
- Use the [SVG logos and marks](./src/assets/presswerk/logos/),
  [app icons](./src/assets/presswerk/icons/),
  [font definitions](./src/assets/presswerk/design/presswerk-fonts.css),
  [fonts and OFL licenses](./src/assets/presswerk/fonts/), and
  [browser icons](./public/assets/brand/) bundled with the frontend.

## Color and appearance

- Use the [semantic color tokens](./src/assets/presswerk/design/presswerk-tokens.css)
  or the [Tailwind and daisyUI aliases](./css/app.css). Define palette values in the token stylesheet and use
  semantic roles in Vue. Paper and Ink anchor light mode. Forest is the light
  action color, and Brass is the dark action color. Pair Brass with dark text.
- Apply explicit Light and Dark choices with the root `data-theme` attribute.
  System mode removes that attribute so CSS follows `prefers-color-scheme`,
  including changes made while Presswerk is open. The browser-local appearance
  choice applies immediately and syncs across tabs. Language and currency use
  the existing settings form and API.
- Pair every status color with its localized label. Use the preorder treatment as
  a classification alongside the delivery status. Reuse `StatusBadge.vue` for
  order statuses and use the danger tokens for destructive actions and errors.

## Layout and interaction

- Use the Forest sidebar with the Paper wordmark and Brass active navigation
  on desktop. On narrow screens, place the wordmark in the header and keep
  Dashboard and Orders within reach at the bottom of the viewport. Use the
  gear in the header to open the popover for settings, appearance, GitHub,
  and the app version. Give both mobile bars the same surface and a subtle
  divider against the content. Use a Brass accent for the active navigation icon.
- Show the cover beside the album and artist. Use the same placeholder in the
  list and detail views. Fall back to it when a list thumbnail fails to load.
  Label the detail placeholder with the localized “No cover”.
- Show success toasts for five seconds, above the bottom navigation on mobile.
  Keep errors and conflicts near the affected controls.
- Use a 4 px spacing grid, 4–12 px corner radii, and restrained borders. Use
  a distinct surface behind tables, forms, and summary cards. Keep data and
  actions readable on narrow screens and allow long album titles to wrap.
- Reuse daisyUI controls, with 40 px control height and 44 px on touch layouts
  where practical. Provide a visible keyboard focus outline and a clear active
  navigation state. Keep delete confirmation on its dedicated page.
- Review populated and empty views, forms, and visible focus at desktop and
  mobile sizes in both palettes. Check System mode with both OS preferences.

## Future sections

App navigation uses named routes and a shared shell. Collection management can
reuse the shell, typography, surfaces, and data layouts with its own routes and
domain vocabulary. The visual system supports a range of physical music formats.

A future account area can use the same shell and controls, with account data and
preferences scoped to the signed-in user. The current appearance preference
belongs to the browser. Account-specific appearance would need an explicit
preference scope and migration policy.
