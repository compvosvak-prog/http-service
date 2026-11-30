package app;

import app.domain.RentalService;
import app.http.CustomerHandlers;
import app.http.Response;
import app.http.Router;
import app.http.VehicleHandlers;
import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.Executors;

public class Main {

    private static final int DEFAULT_PORT = 8080;

    public static void main(String[] args) throws IOException {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("Использование: Main [порт]");
                System.exit(1);
            }
        }

        System.setProperty("sun.net.httpserver.maxReqTime", "10");
        System.setProperty("sun.net.httpserver.maxRspTime", "60");

        JsonMapper mapper = JsonMapper.builder().build();
        RentalService service = new RentalService(Clock.systemUTC());

        Router router = new Router(mapper);
        router.add("GET", "/ping", request -> Response.ok(Map.of("message", "pong")));
        new VehicleHandlers(service).register(router);
        new CustomerHandlers(service).register(router);

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", router);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("Сервер запущен: http://localhost:" + port + "/ping");
    }
}
