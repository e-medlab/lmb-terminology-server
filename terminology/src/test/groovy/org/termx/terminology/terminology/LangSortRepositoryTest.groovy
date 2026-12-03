package org.termx.terminology.terminology

import com.kodality.commons.db.repo.BaseRepository
import com.kodality.commons.exception.ApiClientException
import com.kodality.commons.model.QueryParams
import org.termx.terminology.terminology.codesystem.CodeSystemRepository
import org.termx.terminology.terminology.mapset.MapSetRepository
import org.termx.terminology.terminology.namingsystem.NamingSystemRepository
import org.termx.terminology.terminology.valueset.ValueSetRepository
import org.termx.ts.codesystem.CodeSystemQueryParams
import org.termx.ts.mapset.MapSetQueryParams
import org.termx.ts.namingsystem.NamingSystemQueryParams
import org.termx.ts.valueset.ValueSetQueryParams
import org.springframework.jdbc.core.JdbcTemplate
import spock.lang.Specification

/**
 * The list endpoints sort a per-language json object by the {@code lang} request parameter, and the language is written
 * into the order-by expression. Only a language tag may reach the sql; anything else is refused with 400. No database
 * is available to these tests, so they check the SQL the repositories send.
 */
class LangSortRepositoryTest extends Specification {
  static final String INJECTION = "et'||(select 1/0)||'"

  List<String> sqls = []

  private <R extends BaseRepository> R repository(R repository) {
    def jdbc = Mock(JdbcTemplate)
    jdbc.query(*_) >> { args -> sqls << args[0]; [] }
    jdbc.queryForObject(*_) >> { args -> sqls << args[0]; 1 }
    repository.jdbcTemplate = jdbc
    return repository
  }

  private static QueryParams params(QueryParams params, String sort, String lang) {
    params.sort = [sort]
    params.lang = lang
    params.limit = 10
    return params
  }

  def "#name sorts by #sort in the requested language"() {
    when:
    repository(repo).query(params(queryParams, sort, "en"))

    then:
    sqls.any { it.replaceAll(/\s+/, " ").contains("order by " + expected) }

    where:
    name             | repo                         | queryParams                   | sort          | expected
    "value sets"     | new ValueSetRepository()     | new ValueSetQueryParams()     | "name"        | "vs.title ->> 'en' asc"
    "code systems"   | new CodeSystemRepository()   | new CodeSystemQueryParams()   | "description" | "cs.description ->> 'en' asc"
    "map sets"       | new MapSetRepository()       | new MapSetQueryParams()       | "name"        | "ms.names ->> 'en' asc"
    "naming systems" | new NamingSystemRepository() | new NamingSystemQueryParams() | "name"        | "ns.names ->> 'en' asc"
  }

  def "#name refuses a lang that is not a language tag, with 400 and before any sql is sent: #lang (sort #sort)"() {
    when:
    repository(repo).query(params(queryParams, sort, lang))

    then:
    def e = thrown(ApiClientException)
    e.httpStatus == 400
    e.issues*.code == ["TC119"]
    sqls.every { !it.contains(lang) }

    where:
    [name, repo, queryParams, sort, lang] << [
        ["value sets", { new ValueSetRepository() }, { new ValueSetQueryParams() }, ["name", "id"]],
        ["code systems", { new CodeSystemRepository() }, { new CodeSystemQueryParams() }, ["description", "id"]],
        ["map sets", { new MapSetRepository() }, { new MapSetQueryParams() }, ["name", "id"]],
        ["naming systems", { new NamingSystemRepository() }, { new NamingSystemQueryParams() }, ["name", "id"]],
    ].collectMany { n, r, p, sorts ->
      [sorts, [INJECTION, "et'; drop table x; --", "et' or '1'='1"]].combinations().collect { srt, l -> [n, r(), p(), srt, l] }
    }
  }

  def "#name keeps the earlier behaviour when no lang is sent"() {
    when:
    repository(repo).query(params(queryParams, "id", lang))

    then:
    sqls.any { it.replaceAll(/\s+/, " ").contains("order by id asc") }

    where:
    [name, repo, queryParams, lang] << [
        ["value sets", new ValueSetRepository(), new ValueSetQueryParams()],
        ["naming systems", new NamingSystemRepository(), new NamingSystemQueryParams()],
    ].collectMany { r -> [null, ""].collect { r + [it] } }
  }
}
