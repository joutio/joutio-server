-- L'entraînement ne part plus jamais seul : le joueur le choisit pendant sa recherche.
alter table player drop column auto_train_on_timeout;
