package com.neo4j.app;

import org.neo4j.driver.types.Node;

// O record já define os campos, getters e construtor
public record Person(String id,
                     String name) {

    /**
     * Cria uma instância de Person a partir de um objeto Node do driver.
     * @param node O nó (:Person) retornado pela query.
     * @return Um novo record Person.
     */
    public static Person fromNode(Node node) {
        // Usamos elementId() para pegar o ID interno do nó
        // e get("property").asString() para pegar as propriedades.
        return new Person(
                node.elementId(),
                node.get("name").asString()
        );
    }
}