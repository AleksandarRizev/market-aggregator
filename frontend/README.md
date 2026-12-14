# PazarMK - frontend

React 19 + Vite single-page aplikacija. Za celosnata slika vidi go [README-to na proektot](../README.md).

```bash
npm install
npm run dev      # http://localhost:5173, /api se proksira na http://localhost:8080
npm run build    # production build vo dist/
npm run lint
```

- `src/api/` - po eden Axios modul za sekoj API resurs; `client.js` go dodava JWT-to i go osvezuva pri 401.
- `src/pages/` - po edna lazy stranica za sekoja ruta (`React.lazy` + `Suspense`).
- `src/components/` - `common/` (osnovni UI elementi), `layout/` (navbar, footer, izgled za najava), `product/`
  (karticki, tabela za sporedba, grafikon so istorija na ceni, dijalog za izvestuvanje), `listing/` (filteri + beskonecna mreza), `admin/`.
- `src/store/` - Zustand stores: auth (access tokenot samo vo memorija), lista za pazaruvanje (zapametena), toast poraki.
- Podatocite se vcituvaat nasekade so TanStack React Query; delovite od stranicata na proizvodot (zaglavie, tabela
  za sporedba, grafikon so istorija) imaat posebni queries, pa se vcituvaat i osvezuvaat nezavisno.
