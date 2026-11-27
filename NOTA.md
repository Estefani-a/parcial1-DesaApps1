\*\*Decisión:\*\* refactoricé el estado del panel para que haya una sola fuente de verdad: el ViewModel guarda solo el id de la unidad seleccionada, y la ficha y la lista filtrada se calculan desde la flota completa (rows).

\*\*Síntoma:\*\* con G1-02 abierto en la ronda A, al actualizar a B la lista mostraba Ascensor 22 % pero la ficha seguía en Recepción 76 %, porque guardaba una copia del robot; y si la unidad desaparecía de la ronda, la ficha quedaba abierta.

\*\*Complementos:\*\* el repositorio valida cada ronda antes de guardarla en SQLite, y las revisiones se guardan en una tabla propia (reviewed) que la actualización de la flota no borra.

\*\*Prueba 1:\*\* entrada: ronda A y luego B; acción: abrir G1-02 y actualizar; resultado: la ficha pasa a mostrar Ascensor 22 % sin cerrarse.

\*\*Prueba 2:\*\* entrada: ronda invalida (AMR-03 con 145 %); acción: actualizar y reiniciar la app; resultado: aparece "Ronda rechazada…" y se conserva la copia de la ronda anterior.

