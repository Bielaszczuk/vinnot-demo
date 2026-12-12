package com.vinnot.activity.application.command.handler;

import com.vinnot.activity.application.command.model.RecordContentViewCommand;
import com.vinnot.activity.application.port.in.RecordContentViewUseCase;
import com.vinnot.activity.application.port.out.ContentViewRepositoryPort;
import com.vinnot.activity.application.port.out.ViewedContentPort;
import com.vinnot.activity.domain.model.ContentKind;
import com.vinnot.shared.domain.exception.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class RecordContentViewCommandHandler implements RecordContentViewUseCase {
    private final ContentViewRepositoryPort views;
    private final ViewedContentPort content;
    private final Clock clock;

    @Autowired
    public RecordContentViewCommandHandler(ContentViewRepositoryPort views, ViewedContentPort content) {
        this(views, content, Clock.systemUTC());
    }

    RecordContentViewCommandHandler(ContentViewRepositoryPort views, ViewedContentPort content, Clock clock) {
        this.views = views;
        this.content = content;
        this.clock = clock;
    }

    /** Records the view; a view of content that does not exist answers not found and stores nothing. */
    @Override
    @Transactional
    public void execute(RecordContentViewCommand command) {
        if (!content.exists(command.kind(), command.entityId())) {
            throw new EntityNotFoundException(entityName(command.kind()), command.entityId());
        }
        views.record(command.userId(), command.kind(), command.entityId(), clock.instant());
    }

    private static String entityName(ContentKind kind) {
        return switch (kind) {
            case WINE -> "Wine";
            case ROUTE -> "Wine route";
            case EVENT -> "Event";
            case WINERY -> "Winery";
        };
    }
}
