const RECIPE_DB_VERSION = 1;

export class RecipeDBInit extends CustomEvent<void> {
    static EVENT_NAME = 'recipedb-init';

    constructor() {
        super(RecipeDBInit.EVENT_NAME);
    }
}

type RecipeDBStatusDetail = { message: string };
export class RecipeDBStatus extends CustomEvent<RecipeDBStatusDetail> {
    static EVENT_NAME = 'recipedb-status';

    constructor(message: string) {
        super(RecipeDBStatus.EVENT_NAME, {detail: {message}});
    }
}

export class RecipeDBDone extends CustomEvent<void> {
    static EVENT_NAME = 'recipedb-done';

    constructor() {
        super(RecipeDBDone.EVENT_NAME);
    }
}

/**
 * Simple fetch wrapper with some error handling and body parsing based on content type.
 * @param url The URL to fetch data from.
 * @returns A Promise that resolves with the parsed response body, or rejects with an error if the request fails.
 */
async function request(url: string): Promise<any> {
    let resp = await fetch(url);
    const contentType = resp.headers.get('Content-Type');
    let body: any;

    if (contentType?.includes('application/json')) {
        body = await resp.json();
    } else {
        body = await resp.text();
    }

    if (!resp?.ok) {
        throw new Error("Request Failed", {cause: body});
    }

    return body;
}


/**
 * Promisifies the completion of an IndexedDB transaction.
 * Resolves when the transaction completes successfully, and rejects if an error occurs.
 * @param txn The IDBTransaction to monitor for completion.
 * @returns A Promise that resolves when the transaction completes, or rejects on error.
 */
function _complete(txn: IDBTransaction): Promise<void> {
    return new Promise((resolve, reject) => {
        txn.addEventListener('complete', () => {
            resolve();
        }, {once: true});

        txn.addEventListener('error', (event) => {
            const err = (event.target as any).error;
            reject(err);
        }, {once: true});
    });
}

/**
 * Fetches JSON data from the specified URL and populates the given object store in the IndexedDB database.
 * @param db The IDBDatabase instance to use for the transaction.
 * @param dataUrl The URL to fetch the JSON data from.
 * @param storeName The name of the object store to populate with the fetched data.
 * @returns A Promise that resolves when the data has been successfully loaded into the database.
 * @throws Will throw an error if the fetch request fails or if there is an issue with the database transaction.
 */
async function loadData(db: IDBDatabase, dataUrl: string, storeName: string) {
    console.info(`Loading data from ${dataUrl} into '${storeName}'`);

    const data = await request(dataUrl);
    const txn = db.transaction(storeName, 'readwrite');

    for (const item of data) {
        txn.objectStore(storeName).add(item);
    }

    await _complete(txn);

    window.dispatchEvent(new RecipeDBStatus(`Loaded '${storeName}'`));

    console.info(`Finished populating ${storeName}`);
}

/**
 * Creates all object stores for the recipeDB.
 * @param db The IDBDatabase instance to initialize the schema on.
 */
async function initSchema(db: IDBDatabase) {
    const itemStore = db.createObjectStore('items', {keyPath: 'id'});
    const fluidStore = db.createObjectStore('fluids', {keyPath: 'id'});
    const itemGroupStore = db.createObjectStore('itemGroups', {keyPath: 'id'});
    const fluidGroupStore = db.createObjectStore('fluidGroups', {keyPath: 'id'});
    const recipeStore = db.createObjectStore('recipes', {keyPath: 'id'});

    await Promise.all([
        _complete(itemStore.transaction),
        _complete(fluidStore.transaction),
        _complete(itemGroupStore.transaction),
        _complete(fluidGroupStore.transaction),
        _complete(recipeStore.transaction)
    ]);
}

/** Loads all recipe data into the IndexedDB database. This function is called during the database upgrade process to populate the object stores with initial data.
 * @returns A Promise that resolves when all recipe data has been loaded into the database.
 * @throws Will throw an error if any of the data loading operations fail.
 */
async function loadRecipeData(db: IDBDatabase) {
    await Promise.all([
        loadData(db, '/recipe-data/items.json', 'items'),
        loadData(db, '/recipe-data/fluids.json', 'fluids'),
        loadData(db, '/recipe-data/item_groups.json', 'itemGroups'),
        loadData(db, '/recipe-data/fluid_groups.json', 'fluidGroups'),
        loadData(db, '/recipe-data/recipes.json', 'recipes')
    ]);
}


export function openDB(): Promise<IDBDatabase> {
    return new Promise((resolve, reject) => {
        const open = indexedDB.open('RecipeDB', RECIPE_DB_VERSION);

        open.addEventListener('error', (event) => {
            const err = (event.target as any).error;
            reject(err);
        })

        open.addEventListener('upgradeneeded', async () => {
            const db = open.result;
            window.dispatchEvent(new RecipeDBInit());
            await initSchema(db);
            await loadRecipeData(db);
            window.dispatchEvent(new RecipeDBDone());
        })

        open.addEventListener('success', () => {
            const db = open.result;
            resolve(db);
        });

    });
}
