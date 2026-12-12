package com.vinnot.activity.application.port.out;

import com.vinnot.activity.domain.model.ContentKind;

import java.util.UUID;

/** Tells whether the content a view points at exists, so views of missing content are not stored. */
public interface ViewedContentPort {

    /**
     * @param kind the kind of content
     * @param id   the content ID
     * @return whether a wine, route, event or winery with that ID exists
     */
    boolean exists(ContentKind kind, UUID id);
}
