package br.com.orlandoburli.procurement.controller;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.orlandoburli.procurement.component.chat.SessionIds;
import br.com.orlandoburli.procurement.service.SessionDeletionService;

/** There is no login, so whoever knows the id of a conversation can delete it. */
@RestController
@Profile("!worker")
public class SessionController {

    private final SessionDeletionService sessions;

    public SessionController(SessionDeletionService sessions) {
        this.sessions = sessions;
    }

    @DeleteMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        sessions.delete(SessionIds.resolve(id));
    }
}
