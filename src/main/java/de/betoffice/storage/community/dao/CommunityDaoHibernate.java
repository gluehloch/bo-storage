/*
 * ============================================================================
 * Project betoffice-storage
 * Copyright (c) 2000-2026 by Andre Winkler. All rights reserved.
 * ============================================================================
 *          GNU GENERAL  LICENSE
 *  TERMS AND CONDITIONS FOR COPYING, DISTRIBUTION AND MODIFICATION
 *
 *   This program is free software; you can redistribute it and/or modify
 *   it under the terms of the GNU General  License as published by
 *   the Free Software Foundation; either version 2 of the License, or
 *   (at your option) any later version.
 *
 *   This program is distributed in the hope that it will be useful,
 *   but WITHOUT ANY WARRANTY; without even the implied warranty of
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *   GNU General  License for more details.
 *
 *   You should have received a copy of the GNU General  License
 *   along with this program; if not, write to the Free Software
 *   Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA  02111-1307  USA
 *
 */

package de.betoffice.storage.community.dao;

import static de.betoffice.storage.hibernate.FilterBuilder.filter;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import jakarta.persistence.TypedQuery;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import de.betoffice.storage.community.CommunityDao;
import de.betoffice.storage.community.CommunityFilter;
import de.betoffice.storage.community.entity.CommunityEntity;
import de.betoffice.storage.community.entity.CommunityReference;
import de.betoffice.storage.hibernate.AbstractCommonDao;
import de.betoffice.storage.season.entity.SeasonReference;
import de.betoffice.storage.user.entity.UserEntity;

@Repository("communityDao")
public class CommunityDaoHibernate extends AbstractCommonDao<CommunityEntity> implements CommunityDao {

    public CommunityDaoHibernate() {
        super(CommunityEntity.class);
    }

    @Override
    public Optional<CommunityEntity> find(CommunityReference reference) {
        TypedQuery<CommunityEntity> query = getEntityManager()
                .createQuery("from CommunityEntity c left join fetch c.users where c.reference.shortName = :shortName",
                        CommunityEntity.class)
                .setParameter("shortName", reference.getShortName());
        return singleResult(query);
    }

    @Override
    public List<CommunityEntity> find(String name) {
        return getEntityManager()
                .createQuery("from CommunityEntity c left join fetch c.users where c.name = :name",
                        CommunityEntity.class)
                .setParameter("name", name)
                .getResultList();
    }

    @Override
    public Page<CommunityEntity> findAll(CommunityFilter communityFilter, Pageable pageable) {
        long total = countAll();

        Optional<String> sqlsort = Optional.empty();
        if (pageable.getSort().isSorted()) {
            sqlsort = Optional
                    .of("ORDER BY " + pageable.getSort().stream()
                            .map(s -> (s.getProperty().equals("shortName")
                                    ? "reference.shortName"
                                    : s.getProperty())
                                    + ' ' + s.getDirection().name())
                            .collect(Collectors.joining(", ")));
        }

        TypedQuery<CommunityEntity> communityQuery = getEntityManager()
                .createQuery(
                        "FROM "
                                + " CommunityEntity c "
                                + "WHERE "
                                + filter("shortName", "c.reference.shortName")
                                + " AND "
                                + filter("name", "c.name")
                                + sqlsort.orElse(""),
                        CommunityEntity.class)
                .setParameter("shortName", communityFilter.getShortName())
                .setParameter("name", communityFilter.getName());

        if (pageable.isPaged()) {
            communityQuery.setFirstResult((int) pageable.getOffset());
            communityQuery.setMaxResults(pageable.getPageSize());
        } else {
            //communityQuery.setFetchSize(0);
            communityQuery.setMaxResults(Integer.MAX_VALUE);
        }

        List<CommunityEntity> communities = communityQuery.getResultList();

        return new PageImpl<>(communities, pageable, total);
    }

    private long countAll() {
        return getEntityManager()
                .createQuery("select count(*) from CommunityEntity c", Long.class)
                .getSingleResult();
    }

    @Override
    public boolean hasMembers(CommunityReference community) {
        return !findMembers(community).getUsers().isEmpty();
    }

    @Override
    public CommunityEntity findMembers(CommunityReference community) {
        return getEntityManager()
                .createQuery(
                        "select c from CommunityEntity c left join fetch c.users where c.reference.shortName = :communityShortName",
                        CommunityEntity.class)
                .setParameter("communityShortName", community.getShortName())
                .getSingleResult();
    }

    @Override
    public List<CommunityEntity> find(SeasonReference seasonReference) {
        return getEntityManager()
                .createQuery("from CommunityEntity c "
                        + "where c.season.reference.name = :name "
                        + "      and c.season.reference.year = :year", CommunityEntity.class)
                .setParameter("name", seasonReference.getName())
                .setParameter("year", seasonReference.getYear())
                .getResultList();
    }

    @Override
    public Page<UserEntity> findPotentialCommunityMembers(CommunityReference communityRef, Pageable pageable) {
        String sql = """
                SELECT
                    u
                FROM
                    UserEntity u
                WHERE
                    u.id NOT IN
                    (
                        SELECT
                            m.id
                        FROM
                            CommunityEntity c
                            JOIN c.users m
                        WHERE
                            c.reference.shortName = :communityShortName
                    )
                """;
        String countAll = """
                SELECT
                    count(u)
                FROM
                    UserEntity u
                WHERE
                    u.id NOT IN
                    (
                        SELECT
                            m.id
                        FROM
                            CommunityEntity c
                            JOIN c.users m
                        WHERE
                            c.reference.shortName = :communityShortName
                    )
                """;
        int total = getEntityManager()
                .createQuery(countAll, Long.class)
                .setParameter("communityShortName", communityRef.getShortName())
                .getSingleResult()
                .intValue();

        String sqlsort = "ORDER BY u.nickname";
        if (pageable.getSort().isSorted()) {
            sqlsort = "ORDER BY " + pageable.getSort().stream()
                    .map(s -> s.getProperty().equals("nickname") ? "u.nickname"
                            : s.getProperty() + ' ' + s.getDirection().name())
                    .collect(Collectors.joining(", "));
        }

        List<UserEntity> resultList = getEntityManager()
                .createQuery(sql + " " + sqlsort, UserEntity.class)
                .setParameter("communityShortName", communityRef.getShortName())
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList();

        return new PageImpl<>(resultList, pageable, total);
    }

}
