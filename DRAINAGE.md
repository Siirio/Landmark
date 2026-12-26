# Drainage rivers: design, not built

Today a river runs wherever the ridge noise is near zero. It cannot start in highlands, merge or widen with its
catchment, and it can close into a ring.

## Grid

- A **region** is 4096 × 4096 blocks, solved on nodes 32 blocks apart: 128 × 128 = 16,384 nodes
- A node's height is `Land.uplift` (land before rivers), which is a pure function of seed and position
- Water drains by priority flood from every ocean node inwards: each node points at the neighbour it was reached
  from, so no path can loop or end in a pit. Flat lakes appear where the flood had to rise
- A node's flow is the number of nodes draining through it. Flow above a threshold is a river; width and depth grow
  with its square root
- Terrain reads the river segments within 64 blocks of a column, bends them with noise, and cuts the valley to the
  segment's bed height, interpolated between its ends

## Borders

Two regions must agree on every river that crosses between them without either reading the other's solve.

- A coarse **parent grid** (64,768 × 64,768 blocks, nodes 512 apart) is solved the same way first. It fixes where
  the large rivers go, and with what flow
- Where a parent river crosses a region border, the crossing point, bed height and flow are computed from the parent
  grid and a hash of the border edge. Both neighbours get the same values
- Inside a region those crossings are fixed inlets and outlets. Small streams never cross a border: each drains to a
  river inside its own region

## Cost (estimates, not measured)

| Step | When | Estimate |
|---|---|---|
| Region solve | first chunk in a region | 16,384 `uplift` calls plus a heap pass: 20–60 ms on one thread |
| Parent solve | first chunk in 64,768 blocks | about the same |
| Per chunk afterwards | every chunk | segment lookup for 256 columns: under 0.2 ms |
| Memory | per cached region | about 100 KB |

A region covers 65,536 chunks, so the solve is under 1 µs per chunk when spread over it. The stall lands on one
chunk; it must not be hidden by holding the player or budgeting work, so the solve has to be fast or run ahead on a
worker thread.

## Open questions before building

- `uplift` needs climate, which outside chunk generation costs eight density samples per node
- Landforms must be placed after drainage, or the drainage must treat them as ground
- Whether Streams Reflowing still finds usable small rivers beside these
- The sea must be reachable: a continent larger than a parent region needs inland lakes as outlets
