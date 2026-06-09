# VariantBridge

A tiny, config-driven Fabric mod for Minecraft 1.21.11 that lets **"variant" items count as their
stock counterpart in any recipe** — vanilla or modded, present or future.

## What it does

Mods like *More Stick Variants* add drop-in equivalents of a vanilla item (oak/birch/… sticks for
`minecraft:stick`). Other mods' recipes hard-code the stock item, so the variants don't work in them.

VariantBridge fixes that globally with a match-time mixin on `Ingredient`: if a recipe slot accepts a
stock item **and** the item being tested is in one of that stock's variant tags, the slot accepts it
too. Both the shaped (`test`) and shapeless (`acceptsItem`) matching paths are covered.

- **Recipe-agnostic** — works for every recipe that matches through vanilla `Ingredient`, including
  recipes added by future mods. No per-recipe patching, ever.
- **Purely additive** — it only ever *adds* a match, so it can never break an existing recipe.

## Config

`config/variantbridge.json` is created on first run. Add one mapping per variant family:

```json
{ "stock": "minecraft:stick", "variantTags": ["mstv-base:sticks", "c:rods/wooden"] }
```

Shipped defaults cover the stick family (fixing e.g. Hammers & Excavators) and the torch family.
Restart after editing.

> Tip: don't map a single tier to a cross-tier tool/weapon tag (e.g. one that mixes wood…netherite),
> or a wooden variant could satisfy a netherite recipe.

MIT licensed.
