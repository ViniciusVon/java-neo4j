package com.neo4j.app;

import org.neo4j.driver.Value;
import org.neo4j.driver.types.Node;

import java.util.List;

public record Movie(String id,
                    String title,
                    List<Person> actors) {

    /**
     * Cria uma instância de Movie a partir de um objeto Value do driver.
     * Usamos Value porque a query retorna um mapa contendo o filme e a lista de atores.
     * @param movieValue O valor (:Movie) retornado pela query.
     * @return Um novo record Movie.
     */
    public static Movie fromValue(Value movieValue) {
        // Agora tratamos movieValue como a fonte direta dos dados (um mapa)
        String id = movieValue.get("id").asString();
        String title = movieValue.get("title").asString();

        // A lógica para mapear os atores já estava correta
        List<Person> mappedActors = movieValue.get("actors").asList(value ->
                Person.fromNode(value.asNode())
        );

        // Chama o construtor do record com os dados extraídos do mapa
        return new Movie(id, title, mappedActors);
    }
}