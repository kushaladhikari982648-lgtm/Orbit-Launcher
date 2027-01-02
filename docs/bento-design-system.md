# Orbit bento design system

The whole Orbit Launcher UI — launcher dashboard, dock and icon rail, settings
workspace, downloads screens, account screens, custom dashboard buttons, and
the in-game overlay panels — is built from one shared set of "bento" tiles:
flat deep-navy rounded rectangles with uniform corner radii, hairline borders,
and a single cyan-to-violet accent gradient reserved for primary actions.

## Tokens

| Token | Radius | Fill | Border | Usage |
| --- | --- | --- | --- | --- |
| `bento_tile` | 22dp | `#D91B2136` deep navy | 1dp `#33FFFFFF` | base tile (new layouts) |
| `bento_tile_bright` | 22dp | `#E6303455→#E6242C4E` gradient | 1dp `#4DFFFFFF` | raised/featured tiles |
| `bento_tile_accent` | 22dp | cyan→violet gradient | 1dp `#66FFFFFF` | hero accents (new layouts) |
| `bento_chip` | 14dp | `#CC232B4A` | 1dp `#33FFFFFF` | chips, statuses, mini rows |
| `launcher_workspace_card` / `orbit_glass_panel` | 26dp | `#D91B2136` | 1dp `#33FFFFFF` | screen-level panels (settings/downloads/workspace columns) |
| `orbit_glass_chip` | 14dp | `#CC232B4A` | 1dp `#33FFFFFF` | account chip, status chips, spinners |
| `orbit_glass_circle` | 18dp | `#CC232B4A` | 1dp `#33FFFFFF` (selected: 2dp accent) | icon-rail squircles, dock round buttons |
| `orbit_tile_bg` / `OrbitToolTile` | 22dp | `#CC273053` | 1dp `#40FFFFFF` (pressed: accent ring) | tools grid, menu tiles |
| `orbit_nav_button_bg` / `OrbitModernNav` | 18dp | `#B3232B4A` | 1dp `#33FFFFFF` | sidebar nav buttons |
| `orbit_preference_row` | 16dp | `#B3232B4A` | 1dp `#2EFFFFFF` | list rows, preference rows |
| `orbit_auth_hero` | 28dp | `#DD1B2136` | 1dp `#40FFFFFF` | sign-in hero card |
| `orbit_auth_choice` | 18dp | `#CC232B4A` | 1dp `#33FFFFFF` | auth provider buttons |
| `orbit_auth_input` / `orbit_search_field` | 16dp | `#B3232B4A` | accent ring when focused | text inputs |
| `orbit_play_button` / `orbit_play_fab` | 22dp / 24dp | cyan→violet gradient | white stroke | the Play action only |
| `orbit_modern_primary_fill` / `orbit_primary_button` | 16dp | cyan→violet gradient | 1dp `#66FFFFFF` | primary action buttons (search, login) |
| `orbit_dock_bg` | 40dp pill | `#E61B2136` | 1dp `#40FFFFFF` | landscape dock bar |
| `orbit_profile_selected` | 18dp | `#E62A3153` | 2dp accent | selected profile row |
| `mine_tile_unfocused/focused` | 16dp | `#B3232B4A` / pressed accent | 1dp | MineButton rows (replaced the legacy 9-patches) |
| `background_control_editor` | 18dp | `#E61B2136` | 1dp `#33FFFFFF` | in-game side dialog / control editor panel |
| `orbit_floating_button` | 18dp | `#CC232B4A` | 1dp `#40FFFFFF` | in-game drawer button |
| `orbit_spinner_popup` | 22dp | `#F21B2136` | 1dp `#40FFFFFF` | dropdown popups |
| `orbit_modern_stat` | 18dp | `#CC232B4A` | 1dp `#33FFFFFF` | custom dashboard buttons, summary tiles |

## Rules

1. **Radii ladder.** 26dp for screen panels, 22dp for large tiles, 18dp for
   squircles/nav rows, 16dp for buttons/inputs/rows, 14dp for chips. One
   radius per element size — never mix two radii in the same container.
2. **Flat fills.** Tiles are flat deep navy. The cyan→violet gradient is the
   only allowed gradient fill and is reserved for primary actions (Play,
   search, login).
3. **Hairline borders.** Every tile keeps a 1dp white border at `#20–40`
   alpha. Selected/primary states upgrade to the `#FF38E1FF` accent ring
   (2dp on selected tiles, 1.5dp on pressed/focused).
4. **Gaps, not dividers.** Tiles are separated by 8–12dp gutters; no divider
   lines inside tile groups.
5. **Panel opacity.** Landscape overlay panels tagged `orbit_panel` keep the
   user-facing panel-opacity preference (alpha is applied in code).
6. **Compatibility.** Shapes avoid attributes above API 21 (no
   `paddingHorizontal` in layouts); legacy selectors keep their state order.

The legacy 9-patch MineButton chrome was removed; `mine_button_background`
now points at the bento tile shapes.
