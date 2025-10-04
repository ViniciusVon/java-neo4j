package com.neo4j.app;

// Import the driver
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.QueryConfig;
import org.neo4j.driver.RoutingControl;
import org.neo4j.driver.types.Node;
import org.neo4j.driver.types.Relationship;
import org.neo4j.driver.types.Path;
import org.neo4j.driver.Values;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.time.ZonedDateTime;
import java.time.ZoneId;

public class App {
    public static void main(String[] args) {
        AppProperties.loadProperties();

        final String personCypher = """
        MATCH (person:Person {name: $name})
        RETURN person
        """;

        final String movieCypher = """
        MATCH (movie:Movie)
        LIMIT 1
        RETURN movie {
            id: elementId(movie),
            .*,
            actors: [(actor:Person)-[:ACTED_IN]->(movie) | actor]
        } AS movie
        """;
        final String name = "Tom Hanks";

        final String cypherGraphTypes = """
        MATCH path = (person:Person)-[actedIn:ACTED_IN]->(movie:Movie {title: $title})
        RETURN path, person, actedIn, movie
        """;
        final String titleGraphTypes = "Toy Story";

        String dtstring="2024-05-15T14:30:00-03:00";
        var datetime = ZonedDateTime.of(2024, 05, 15, 14, 30, 00, 0, ZoneId.of("-03:00"));

        // Create a new Neo4j driver instance
        var driver = GraphDatabase.driver(
                System.getProperty("NEO4J_URI"), // (1)
                AuthTokens.basic(
                        System.getProperty("NEO4J_USERNAME"), // (2)
                        System.getProperty("NEO4J_PASSWORD"))
        );

        // Verify the connection 
        driver.verifyConnectivity();
        // Execute a Cypher query
        // (1)
        var result = driver.executableQuery(
                "RETURN COUNT {()} AS count"
        ).execute();

        var records = result.records(); // (2)
        var firstRecord = records.get(0);

        final String cypher = """
        MATCH (p:Person {name: $name})-[r:ACTED_IN]->(m:Movie)
        RETURN m.title AS title, r.role AS role
        """;

        var resultCypherQuery = driver.executableQuery(cypher)
                .withParameters(Map.of("name", name))
                .withConfig(QueryConfig.builder()
                        .withRouting(RoutingControl.READ)
                        .build())
                .execute();

        var recordsCypherQuery = resultCypherQuery.records();
        var summaryCypherQuery = resultCypherQuery.summary(); // (2)
        var keysCypherQuery = resultCypherQuery.keys();       // (3)

        var person = driver.executableQuery(personCypher)
                .withParameters(Map.of("name", name))
                .execute()
                .records()
                .stream()
                .map(record -> Person.fromNode(record.get("person").asNode()))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Person not found")); // (2)

        var movie = driver.executableQuery(movieCypher)
                .execute()
                .records()
                .stream()
                .map(record -> Movie.fromValue(record.get("movie")))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("No movie found"));

        var resultGraphTypes = driver.executableQuery(cypherGraphTypes)
                .withParameters(Map.of("title", titleGraphTypes))
                .execute();

        var recordsGraphTypes = resultGraphTypes.records();
        System.out.println("====================GRAPH TYPES & RELATIONSHIPS & PATHS=======================================");
        recordsGraphTypes.forEach(r -> {
            Node node = r.get("person").asNode();

            System.out.println("-----------Graph Types-----------------------");
            System.out.println(node.elementId()); // (1)
            System.out.println(node.labels());    // (2)
            System.out.println(node.values());    // (3)

            System.out.println(node.get("name")); // (4)

            Relationship actedIn = r.get("actedIn").asRelationship();
            System.out.println("----------------RelationShip-----------------");
            System.out.println(actedIn.elementId()); // (1)
            System.out.println(actedIn.type()); // (2)
            System.out.println(actedIn.values()); // (3)

            System.out.println(actedIn.get("role")); // (4)

            System.out.println(actedIn.startNodeElementId()); // (5)
            System.out.println(actedIn.endNodeElementId()); // (6)

            Path path = r.get("path").asPath();
            System.out.println("--------------Path-------------------");
            System.out.println(path.nodes()); // (1)
            System.out.println(path.relationships()); // (2)

            System.out.println(path.start()); // (3)
            System.out.println(path.end()); // (4)
            System.out.println(path.length()); // (5)
        });

        var resultDateType = driver.executableQuery("""
        CREATE (e:Event {
            startsAt: $datetime,              // (1)
            createdAt: datetime($dtstring),   // (2)
            updatedAt: datetime()             // (3)
        })
        RETURN e.startsAt AS startsAt, e.createdAt AS createdAt, e.updatedAt AS updatedAt;
        """)
                    .withParameters(
                            Map.of( "datetime", datetime, "dtstring", dtstring )) // (4)
                    .execute();

        System.out.println("====================DATE TYPE=======================================");
        var firstEventDateType = resultDateType.records().get(0);
        var startsAt = firstEventDateType.get("startsAt").asZonedDateTime();
        var createdAt = firstEventDateType.get("createdAt").asZonedDateTime();
        var updatedAt = firstEventDateType.get("updatedAt").asZonedDateTime();
        System.out.println(startsAt);  // 2024-05-15T14:30-03:00
        System.out.println(createdAt); // 2024-05-15T14:30-03:00
        System.out.println(updatedAt); // today's date and time with +00:00 timezone


        System.out.println("====================READING TEMPORAL TYPES=======================================");
        var resultTemporalType = driver.executableQuery("""
        RETURN date() as date, time() as time,
            datetime() as datetime,
            toString(datetime()) as asString;
        """)
                    .execute();

        var recordsTemporalTypes = resultTemporalType.records();
        recordsTemporalTypes.forEach(r -> {
            System.out.println(r.get("date"));      // neo4j.time.Date
            System.out.println(r.get("time"));      // neo4j.time.Time
            System.out.println(r.get("datetime"));  // neo4j.time.DateTime
            System.out.println(r.get("asString"));  // String
        });

        System.out.println("====================DURATIONS=======================================");
        var startsAtDuration = LocalDateTime.now();
        var eventLengthDuration = Duration.ofHours(1).plusMinutes(30);
        var endsAtDuration = startsAtDuration.plus(eventLengthDuration);
        var resultDuration = driver.executableQuery("""
        CREATE (e:Event { startsAt: $startsAt, endsAt: $endsAt,
            duration: $eventLength, // (1)
            interval: duration("PT1H30M") // (2)
        })
        RETURN e
        """)
                    .withParameters(Map.of(
                            "startsAt", startsAtDuration, "endsAt", endsAtDuration, "eventLength", eventLengthDuration
                    ))
                    .execute();

        var eventDuration = resultDuration.records().get(0).get("e").asNode();
        System.out.println(eventDuration.get("startsAt"));
        System.out.println(eventDuration.get("endsAt"));
        System.out.println(eventDuration.get("duration"));
        System.out.println(eventDuration.get("interval"));

        System.out.println("====================CARTESIAN POINT=======================================");

        var resultCartesianPoint = driver.executableQuery("RETURN point({x: 1.23, y: 4.56, z: 7.89}) AS point")
                .withConfig(QueryConfig.builder().withDatabase("neo4j").build())
                .execute();
        var cartesianPoint = resultCartesianPoint.records().get(0).get("point");

        System.out.println(cartesianPoint);
        System.out.println(
                cartesianPoint.asPoint().x() + ", " + cartesianPoint.asPoint().y() + ", " + cartesianPoint.asPoint().z()
        );

        System.out.println("====================WGS84 POINT=======================================");
        var location2d = Values.point(4326, -0.118092, 51.509865);
        System.out.println(location2d.asPoint().x() + ", " +
                location2d.asPoint().y() + ", " +
                location2d.asPoint().srid());

        var location3d = Values.point(4979, -0.086500, 51.504501, 310);
        System.out.println(location3d.asPoint().x() + ", " +
                location3d.asPoint().y() + ", " +
                location3d.asPoint().z() + ", " +
                location3d.asPoint().srid());

        var resultLatLong = driver.executableQuery("""
            RETURN point(
                {latitude: 51.5, longitude: -0.118, height: 100}
            ) AS point
        """)
                .execute();

        var pointLatLong = resultLatLong.records().get(0).get("point");
        var longitude = pointLatLong.asPoint().x();
        var latitude = pointLatLong.asPoint().y();
        var height = pointLatLong.asPoint().z();
        var srid = pointLatLong.asPoint().srid();

        System.out.println(longitude + ", " + latitude + ", " + height + ", " + srid);
        System.out.println(pointLatLong.asPoint());

        System.out.println("====================DISTANCE=======================================");
        var point1Distance = Values.point(7203, 1.23, 4.56);
        var point2Distance = Values.point(7203, 2.34, 5.67);

        var resultDistance = driver.executableQuery("""
        RETURN point.distance($p1, $p2) AS distance
        """)
                .withParameters(
                        Map.of("p1", point1Distance, "p2", point2Distance))
                .execute();

        var distance = resultDistance.records().get(0).get("distance").asDouble();
        System.out.println(distance);

        System.out.println("====================ENTRADA=======================================");
        // Print the count entry
        System.out.println(firstRecord.get("count"));   // (3)

        System.out.println("====================CYPHER QUERY=======================================");
        // Cypher Query
        System.out.println(recordsCypherQuery);
        System.out.println(summaryCypherQuery);
        System.out.println(keysCypherQuery);

        // RETURN m.title AS title, r.role AS role
        recordsCypherQuery.forEach(r -> {
            System.out.println(r.get("title"));
            System.out.println(r.get("role"));
        });


        System.out.println("====================PERSON QUERY=========================================");
        System.out.println(person);
        System.out.println("====================MOVIE QUERY=========================================");
        System.out.println(movie);
        // Parse the results

        // Close the connection
        driver.close();
    }
}
