# -*- coding: utf-8 -*-
"""
从 V1__init.sql 解析 CREATE TABLE，生成 MyBatis-Plus 的 Entity + Mapper。
特点:
  - 字段 100% 对齐 DDL (类型/注释均来自 DDL)
  - 可重复执行: 每次覆盖写出, 但保留人工可改空间小(纯脚手架)
  - 特殊字段自动加注解: id->@TableId(AUTO), deleted->@TableLogic,
    version->@Version, create_time->INSERT 填充, update_time->INSERT_UPDATE 填充
"""
import io
import os
import re

SRC = "C:/Data/003/tms/tds/db/migration/V1__init.sql"
BASE = "C:/Data/003/tms/tds/td-backend/src/main/java/com/huangxin/tds"
ENTITY_DIR = os.path.join(BASE, "entity")
MAPPER_DIR = os.path.join(BASE, "mapper")
BASE_PKG = "com.huangxin.tds"

TYPE_MAP = [
    (re.compile(r"^BIGINT", re.I), "Long"),
    (re.compile(r"^INT", re.I), "Integer"),
    (re.compile(r"^TINYINT", re.I), "Integer"),
    (re.compile(r"^SMALLINT", re.I), "Integer"),
    (re.compile(r"^DATETIME", re.I), "LocalDateTime"),
    (re.compile(r"^TIMESTAMP", re.I), "LocalDateTime"),
    (re.compile(r"^DATE", re.I), "LocalDate"),
    (re.compile(r"^DECIMAL", re.I), "BigDecimal"),
    (re.compile(r"^VARCHAR", re.I), "String"),
    (re.compile(r"^CHAR", re.I), "String"),
    (re.compile(r"^TEXT", re.I), "String"),
    (re.compile(r"^MEDIUMTEXT", re.I), "String"),
    (re.compile(r"^JSON", re.I), "String"),
]


def to_camel(name: str) -> str:
    parts = name.split("_")
    return parts[0] + "".join(p.capitalize() for p in parts[1:])


def to_pascal(name: str) -> str:
    return "".join(p.capitalize() for p in name.split("_"))


def java_type(mysql_type: str) -> str:
    for rx, jt in TYPE_MAP:
        if rx.match(mysql_type):
            return jt
    return "String"  # 兜底


def parse_tables(text: str):
    # 匹配 CREATE TABLE ... (body) ENGINE=InnoDB COMMENT='...';
    blocks = re.findall(r"CREATE TABLE IF NOT EXISTS `?(\w+)`?\s*\((.*?)\)\s*ENGINE=InnoDB\s+COMMENT='(.*?)'\s*;", text, re.S)
    tables = []
    for tbl, body, tbl_comment in blocks:
        cols = []
        for raw in body.splitlines():
            line = raw.strip()
            if not line:
                continue
            if line.startswith("--"):
                continue
            up = line.upper()
            if up.startswith("KEY ") or up.startswith("UNIQUE KEY") or up.startswith("PRIMARY KEY") \
               or up.startswith("CONSTRAINT") or up.startswith("INDEX "):
                continue
            # 列定义: `col` TYPE ...
            m = re.match(r"`?(\w+)`?\s+([A-Za-z]+(?:\([\d,\s]+\))?)\s*(.*)", line, re.S)
            if not m:
                continue
            col = m.group(1)
            mtype = m.group(2).upper()
            rest = m.group(3)
            comment = ""
            cm = re.search(r"COMMENT\s+'(.*?)'", line, re.S)
            if cm:
                comment = cm.group(1)
            is_pk = "PRIMARY KEY" in up
            not_null = "NOT NULL" in up
            cols.append({
                "name": col,
                "type": mtype,
                "java": java_type(mtype),
                "comment": comment,
                "pk": is_pk,
                "not_null": not_null,
            })
        # 表注释
        tcm = re.search(r"\)\s*ENGINE=InnoDB\s+COMMENT='(.*?)'", body, re.S)
        # 回退: 在 CREATE 块附近取 COMMENT
        tables.append({"name": tbl, "cols": cols, "comment": tbl_comment})
    return tables


def gen_entity(t: dict) -> str:
    cls = to_pascal(t["name"])
    lines = []
    lines.append(f"package {BASE_PKG}.entity;\n")
    imports = set()
    imports.add("com.baomidou.mybatisplus.annotation.TableName")
    imports.add("lombok.Data")
    need_table_id = any(c["pk"] for c in t["cols"])
    need_logic = any(c["name"] == "deleted" for c in t["cols"])
    need_version = any(c["name"] == "version" for c in t["cols"])
    need_fill = any(c["name"] in ("create_time", "update_time") for c in t["cols"])
    if need_table_id:
        imports.add("com.baomidou.mybatisplus.annotation.TableId")
        imports.add("com.baomidou.mybatisplus.annotation.IdType")
    if need_logic:
        imports.add("com.baomidou.mybatisplus.annotation.TableLogic")
    if need_version:
        imports.add("com.baomidou.mybatisplus.annotation.Version")
    if need_fill:
        imports.add("com.baomidou.mybatisplus.annotation.TableField")
        imports.add("com.baomidou.mybatisplus.annotation.FieldFill")
    # 类型 import
    types_used = {c["java"] for c in t["cols"]}
    if "BigDecimal" in types_used:
        imports.add("java.math.BigDecimal")
    if "LocalDateTime" in types_used:
        imports.add("java.time.LocalDateTime")
    if "LocalDate" in types_used:
        imports.add("java.time.LocalDate")

    for imp in sorted(imports):
        lines.append(f"import {imp};")
    lines.append("")
    lines.append(f"/**")
    if t["comment"]:
        lines.append(f" * {t['comment']}")
    lines.append(f" * 表名: {t['name']}")
    lines.append(f" */")
    lines.append("@Data")
    lines.append(f'@TableName("{t["name"]}")')
    lines.append(f"public class {cls} {{")
    lines.append("")
    for c in t["cols"]:
        if c["comment"]:
            lines.append(f"    /** {c['comment']} */")
        if c["pk"]:
            lines.append(f'    @TableId(type = IdType.AUTO)')
        elif c["name"] == "deleted":
            lines.append(f"    @TableLogic")
        elif c["name"] == "version":
            lines.append(f"    @Version")
        elif c["name"] == "create_time":
            lines.append(f"    @TableField(fill = FieldFill.INSERT)")
        elif c["name"] == "update_time":
            lines.append(f"    @TableField(fill = FieldFill.INSERT_UPDATE)")
        lines.append(f"    private {c['java']} {to_camel(c['name'])};")
        lines.append("")
    lines.append("}")
    return "\n".join(lines) + "\n"


def gen_mapper(t: dict) -> str:
    cls = to_pascal(t["name"])
    return (
        f"package {BASE_PKG}.mapper;\n\n"
        f"import {BASE_PKG}.entity.{cls};\n"
        f"import com.baomidou.mybatisplus.core.mapper.BaseMapper;\n"
        f"import org.apache.ibatis.annotations.Mapper;\n\n"
        f"/**\n"
        f" * {t['comment'] or cls} Mapper\n"
        f" */\n"
        f"@Mapper\n"
        f"public interface {cls}Mapper extends BaseMapper<{cls}> {{\n"
        f"}}\n"
    )


def main():
    text = io.open(SRC, encoding="utf-8").read()
    tables = parse_tables(text)
    os.makedirs(ENTITY_DIR, exist_ok=True)
    os.makedirs(MAPPER_DIR, exist_ok=True)
    for t in tables:
        with io.open(os.path.join(ENTITY_DIR, to_pascal(t["name"]) + ".java"), "w", encoding="utf-8", newline="\n") as f:
            f.write(gen_entity(t))
        with io.open(os.path.join(MAPPER_DIR, to_pascal(t["name"]) + "Mapper.java"), "w", encoding="utf-8", newline="\n") as f:
            f.write(gen_mapper(t))
    print(f"OK 生成 {len(tables)} 张表的 Entity + Mapper")
    for t in tables:
        print("  -", t["name"], f"({len(t['cols'])} 字段)")


if __name__ == "__main__":
    main()
