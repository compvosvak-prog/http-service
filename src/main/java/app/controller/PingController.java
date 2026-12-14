package app.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PingController {
    public record Ping(String message) {}

    @GetMapping({"/ping", "/ping/"})
    public Ping ping() {
        return new Ping("pong");
    }
}
