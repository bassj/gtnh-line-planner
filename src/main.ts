import { openDB } from './recipe.ts';

import './components/recipe-db-status.ts';

addEventListener('load', async () => {
    await openDB();
});

