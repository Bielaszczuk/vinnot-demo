package com.vinnot.admin.application.query.handler;

import com.vinnot.admin.application.port.in.SearchAdminEventsUseCase;
import com.vinnot.admin.application.port.out.EventQueryPort;
import com.vinnot.admin.application.query.model.SearchAdminEventsQuery;
import com.vinnot.admin.application.query.response.AdminEventSummaryResponse;
import com.vinnot.shared.domain.valueobject.PageQuery;
import com.vinnot.shared.domain.valueobject.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class SearchAdminEventsQueryHandler implements SearchAdminEventsUseCase {

    private final EventQueryPort eventQueryPort;

    @Override
    @Transactional(readOnly = true)
    public PageResult<AdminEventSummaryResponse> execute(SearchAdminEventsQuery query) {
        return eventQueryPort.searchAll(
                query.search(), query.type(), query.city(),
                Objects.isNull(query.sort())
                        ? PageQuery.of(query.page(), query.size())
                        : query.sort().toPageQuery(query.page(), query.size()))
                .map(AdminEventSummaryResponse::fromData);
    }
}

