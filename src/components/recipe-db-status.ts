import './recipe-db-status.css';

import { RecipeDBInit, RecipeDBStatus, RecipeDBDone } from '../recipe.ts';

class RecipeDBStatusDialog extends HTMLElement {
    dialog: HTMLDialogElement;
    status: HTMLParagraphElement;

    connectedCallback() {
        this.dialog = this.querySelector('dialog');
        this.status = this.querySelector('p.status-message');

        this.#addListeners();
    }

    #addListeners() {
        window.addEventListener(RecipeDBInit.EVENT_NAME, () => this.dialog.showModal());
        window.addEventListener(RecipeDBStatus.EVENT_NAME, (e: RecipeDBStatus) =>
                                this.status.innerText = e.detail.message);
        window.addEventListener(RecipeDBDone.EVENT_NAME, () => {
            this.status.innerText = "Done!";
            setTimeout(() => this.dialog.close(), 500);
        });
    }
}

customElements.define('lp-recipe-db-status', RecipeDBStatusDialog);
