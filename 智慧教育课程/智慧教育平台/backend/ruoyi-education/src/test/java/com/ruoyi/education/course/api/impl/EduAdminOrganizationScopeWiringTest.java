package com.ruoyi.education.course.api.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import com.ruoyi.education.course.api.EduAdminOrganizationScopeService;
import com.ruoyi.education.course.api.EduAdminOrganizationScopeStatus;
import com.ruoyi.education.course.mapper.AdminOrganizationScopeMapper;

class EduAdminOrganizationScopeWiringTest
{
    @Test
    void springSelectsProductionConstructorWithoutClockBean()
    {
        AtomicInteger calls = new AtomicInteger();
        AdminOrganizationScopeMapper mapper = (organizationIds, at) -> {
            assertEquals(List.of(10L), List.copyOf(organizationIds));
            assertNotNull(at);
            calls.incrementAndGet();
            return List.of();
        };
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext())
        {
            context.registerBean(AdminOrganizationScopeMapper.class, () -> mapper);
            context.register(EduAdminOrganizationScopeServiceImpl.class);
            context.refresh();

            EduAdminOrganizationScopeService service =
                    context.getBean(EduAdminOrganizationScopeService.class);
            var result = service.listAuthorizedRanges(List.of(10L));
            assertEquals(EduAdminOrganizationScopeStatus.NO_DATA, result.status());
            assertNotNull(result.asOf());
            assertEquals(1, calls.get());
        }
    }
}
