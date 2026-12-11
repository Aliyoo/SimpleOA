package com.example.simpleoa.util;

import com.example.simpleoa.dto.PersonnelFilterDTO;
import com.example.simpleoa.model.PersonnelStatus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

public final class CacheKeyUtil {
    private CacheKeyUtil() {}

    public static String statusListKey(List<PersonnelStatus> statuses) {
        if (statuses == null || statuses.isEmpty()) {
            return "statuses=empty";
        }
        List<PersonnelStatus> sorted = new ArrayList<>(statuses);
        sorted.sort(Comparator.comparing(Enum::name));
        String joined = sorted.stream().map(Enum::name).collect(Collectors.joining(","));
        return "statuses=" + joined;
    }

    public static String searchKey(String keyword, List<PersonnelStatus> statuses) {
        String normalized = keyword == null ? "" : keyword.trim();
        return "kw=" + normalized + "|" + statusListKey(statuses);
    }

    public static String personnelFilterKey(PersonnelFilterDTO filter) {
        if (filter == null) {
            return "filter=null";
        }
        StringBuilder key = new StringBuilder("filter:");
        key.append(statusListKey(filter.getStatuses()));
        key.append("|dept=").append(normalize(filter.getDepartment()));
        key.append("|role=").append(normalize(filter.getRoleName()));
        key.append("|from=").append(dateKey(filter.getHireDateFrom()));
        key.append("|to=").append(dateKey(filter.getHireDateTo()));
        key.append("|kw=").append(normalize(filter.getKeyword()));
        key.append("|includeResigned=").append(Boolean.TRUE.equals(filter.getIncludeResigned()));
        return key.toString();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private static String dateKey(Date date) {
        return date == null ? "" : Long.toString(date.getTime());
    }
}
