# -*- coding: utf-8 -*-
"""
校园二手交易平台（Campus Trade）软件系统开发报告生成脚本
使用 python-docx 库生成 DOCX 格式文件
"""

from docx import Document
from docx.shared import Pt, Cm, Inches, RGBColor, Emu
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_LINE_SPACING
from docx.enum.table import WD_TABLE_ALIGNMENT, WD_ALIGN_VERTICAL
from docx.enum.section import WD_ORIENT
from docx.oxml.ns import qn, nsdecls
from docx.oxml import parse_xml
import os

# ============================================================
# 全局配置
# ============================================================
OUTPUT_FILE = "校园二手交易平台软件系统开发报告.docx"

# 字体配置
FONT_TITLE = "黑体"
FONT_BODY = "宋体"
FONT_CODE = "Consolas"
FONT_TABLE = "宋体"

# ============================================================
# 辅助函数
# ============================================================

def set_cell_shading(cell, color_hex):
    """设置单元格背景色"""
    shading_elm = parse_xml(f'<w:shd {nsdecls("w")} w:fill="{color_hex}"/>')
    cell._tc.get_or_add_tcPr().append(shading_elm)


def set_cell_border(cell, **kwargs):
    """设置单元格边框"""
    tc = cell._tc
    tcPr = tc.get_or_add_tcPr()
    tcBorders = parse_xml(f'<w:tcBorders {nsdecls("w")}></w:tcBorders>')
    for edge, val in kwargs.items():
        element = parse_xml(
            f'<w:{edge} {nsdecls("w")} w:val="{val.get("val", "single")}" '
            f'w:sz="{val.get("sz", "4")}" w:space="0" '
            f'w:color="{val.get("color", "000000")}"/>'
        )
        tcBorders.append(element)
    tcPr.append(tcBorders)


def add_formatted_paragraph(doc, text, style=None, font_name=None, font_size=None,
                            bold=False, italic=False, color=None, alignment=None,
                            space_before=None, space_after=None, line_spacing=None,
                            first_line_indent=None, keep_with_next=False):
    """添加格式化段落"""
    p = doc.add_paragraph()
    if style:
        p.style = style
    run = p.add_run(text)
    if font_name:
        run.font.name = font_name
        run._element.rPr.rFonts.set(qn('w:eastAsia'), font_name)
    if font_size:
        run.font.size = Pt(font_size)
    if bold:
        run.font.bold = True
    if italic:
        run.font.italic = True
    if color:
        run.font.color.rgb = RGBColor(*color)
    if alignment is not None:
        p.alignment = alignment
    if space_before is not None:
        p.paragraph_format.space_before = Pt(space_before)
    if space_after is not None:
        p.paragraph_format.space_after = Pt(space_after)
    if line_spacing is not None:
        p.paragraph_format.line_spacing = line_spacing
    if first_line_indent is not None:
        p.paragraph_format.first_line_indent = Cm(first_line_indent)
    if keep_with_next:
        p.paragraph_format.keep_with_next = True
    return p


def add_body_text(doc, text, indent=True, bold=False, space_after=6):
    """添加正文段落"""
    return add_formatted_paragraph(
        doc, text,
        font_name=FONT_BODY, font_size=10.5,
        bold=bold,
        alignment=WD_ALIGN_PARAGRAPH.JUSTIFY,
        space_after=space_after,
        line_spacing=1.5,
        first_line_indent=0.74 if indent else None
    )


def add_body_text_no_indent(doc, text, bold=False, space_after=6):
    """添加正文段落（无缩进）"""
    return add_formatted_paragraph(
        doc, text,
        font_name=FONT_BODY, font_size=10.5,
        bold=bold,
        alignment=WD_ALIGN_PARAGRAPH.JUSTIFY,
        space_after=space_after,
        line_spacing=1.5
    )


def add_heading_1(doc, text):
    """添加一级标题"""
    p = add_formatted_paragraph(
        doc, text,
        font_name=FONT_TITLE, font_size=16,
        bold=True,
        alignment=WD_ALIGN_PARAGRAPH.LEFT,
        space_before=24, space_after=12,
        keep_with_next=True
    )
    return p


def add_heading_2(doc, text):
    """添加二级标题"""
    p = add_formatted_paragraph(
        doc, text,
        font_name=FONT_TITLE, font_size=14,
        bold=True,
        alignment=WD_ALIGN_PARAGRAPH.LEFT,
        space_before=18, space_after=8,
        keep_with_next=True
    )
    return p


def add_heading_3(doc, text):
    """添加三级标题"""
    p = add_formatted_paragraph(
        doc, text,
        font_name=FONT_TITLE, font_size=12,
        bold=True,
        alignment=WD_ALIGN_PARAGRAPH.LEFT,
        space_before=12, space_after=6,
        keep_with_next=True
    )
    return p


def add_heading_4(doc, text):
    """添加四级标题"""
    p = add_formatted_paragraph(
        doc, text,
        font_name=FONT_TITLE, font_size=11,
        bold=True,
        alignment=WD_ALIGN_PARAGRAPH.LEFT,
        space_before=8, space_after=4,
        keep_with_next=True
    )
    return p


def add_code_block(doc, code_text):
    """添加代码块"""
    for line in code_text.strip().split('\n'):
        p = doc.add_paragraph()
        run = p.add_run(line)
        run.font.name = FONT_CODE
        run.font.size = Pt(9)
        run.font.color.rgb = RGBColor(0x33, 0x33, 0x33)
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(0)
        p.paragraph_format.line_spacing = 1.15
        # 设置段落背景
        pPr = p._element.get_or_add_pPr()
        shd = parse_xml(f'<w:shd {nsdecls("w")} w:fill="F5F5F5" w:val="clear"/>')
        pPr.append(shd)


def add_table(doc, headers, rows, col_widths=None):
    """添加格式化表格"""
    table = doc.add_table(rows=1 + len(rows), cols=len(headers))
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.style = 'Table Grid'

    # 表头
    for i, header in enumerate(headers):
        cell = table.rows[0].cells[i]
        cell.text = ''
        p = cell.paragraphs[0]
        run = p.add_run(header)
        run.font.name = FONT_TABLE
        run.font.size = Pt(9)
        run.font.bold = True
        run.font.color.rgb = RGBColor(0xFF, 0xFF, 0xFF)
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
        set_cell_shading(cell, "2F5496")

    # 数据行
    for r_idx, row in enumerate(rows):
        for c_idx, cell_text in enumerate(row):
            cell = table.rows[r_idx + 1].cells[c_idx]
            cell.text = ''
            p = cell.paragraphs[0]
            run = p.add_run(str(cell_text))
            run.font.name = FONT_TABLE
            run.font.size = Pt(9)
            p.alignment = WD_ALIGN_PARAGRAPH.LEFT
            cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
            if r_idx % 2 == 1:
                set_cell_shading(cell, "D6E4F0")

    # 设置列宽
    if col_widths:
        for row in table.rows:
            for i, width in enumerate(col_widths):
                row.cells[i].width = Cm(width)

    # 表格后空行
    doc.add_paragraph()
    return table


def add_image_if_exists(doc, image_path, width=None, caption=None):
    """插入图片（如果文件存在）"""
    if os.path.exists(image_path):
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run = p.add_run()
        if width:
            run.add_picture(image_path, width=Inches(width))
        else:
            run.add_picture(image_path)
        if caption:
            cap = doc.add_paragraph()
            cap.alignment = WD_ALIGN_PARAGRAPH.CENTER
            cap_run = cap.add_run(caption)
            cap_run.font.name = FONT_BODY
            cap_run.font.size = Pt(9)
            cap_run.font.italic = True
            cap_run.font.color.rgb = RGBColor(0x66, 0x66, 0x66)
            cap.paragraph_format.space_after = Pt(8)
        return True
    else:
        # 图片不存在时添加占位说明
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run = p.add_run(f"[图片占位：{os.path.basename(image_path)}]")
        run.font.name = FONT_BODY
        run.font.size = Pt(9)
        run.font.italic = True
        run.font.color.rgb = RGBColor(0x99, 0x99, 0x99)
        p.paragraph_format.space_after = Pt(8)
        return False


def add_bullet_list(doc, items, level=0):
    """添加项目符号列表"""
    for item in items:
        p = doc.add_paragraph()
        run = p.add_run("  " * level + "• " + item)
        run.font.name = FONT_BODY
        run.font.size = Pt(10.5)
        p.paragraph_format.space_after = Pt(3)
        p.paragraph_format.line_spacing = 1.5
        if level > 0:
            p.paragraph_format.left_indent = Cm(level * 0.74)


def add_numbered_list(doc, items, start=1):
    """添加编号列表"""
    for i, item in enumerate(items, start):
        p = doc.add_paragraph()
        run = p.add_run(f"{i}. {item}")
        run.font.name = FONT_BODY
        run.font.size = Pt(10.5)
        p.paragraph_format.space_after = Pt(3)
        p.paragraph_format.line_spacing = 1.5


def add_page_break(doc):
    """添加分页符"""
    doc.add_page_break()


# ============================================================
# 报告内容生成
# ============================================================

def create_cover_page(doc):
    """创建封面页"""
    # 空行
    for _ in range(4):
        doc.add_paragraph()

    # 标题
    add_formatted_paragraph(
        doc, "校园二手交易平台",
        font_name=FONT_TITLE, font_size=28, bold=True,
        alignment=WD_ALIGN_PARAGRAPH.CENTER,
        space_after=8
    )
    add_formatted_paragraph(
        doc, "（Campus Trade）",
        font_name=FONT_TITLE, font_size=20,
        alignment=WD_ALIGN_PARAGRAPH.CENTER,
        space_after=24
    )
    add_formatted_paragraph(
        doc, "软件系统开发报告",
        font_name=FONT_TITLE, font_size=22, bold=True,
        alignment=WD_ALIGN_PARAGRAPH.CENTER,
        space_after=48
    )

    # 分隔线
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run("━" * 40)
    run.font.color.rgb = RGBColor(0x2F, 0x54, 0x96)
    run.font.size = Pt(12)

    doc.add_paragraph()

    # 信息表
    info_items = [
        ("项目名称", "Campus Trade 校园二手交易平台"),
        ("技术栈", "React 19 + Spring Boot 3.3.4 + Oracle 11g + DeepSeek AI"),
        ("开发周期", "2026年3月 — 2026年4月"),
        ("报告版本", "v5.0"),
        ("撰写日期", "2026年4月29日"),
    ]
    for label, value in info_items:
        p = doc.add_paragraph()
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run1 = p.add_run(f"{label}：")
        run1.font.name = FONT_BODY
        run1.font.size = Pt(12)
        run1.font.bold = True
        run2 = p.add_run(value)
        run2.font.name = FONT_BODY
        run2.font.size = Pt(12)

    add_page_break(doc)


def create_toc_page(doc):
    """创建目录页（单页呈现）"""
    add_formatted_paragraph(
        doc, "目  录",
        font_name=FONT_TITLE, font_size=22, bold=True,
        alignment=WD_ALIGN_PARAGRAPH.CENTER,
        space_after=16
    )

    toc_items = [
        ("一、软件系统开发计划概述", 1, [
            "1.1 项目背景与目标",
            "1.2 开发团队与分工",
            "1.3 技术选型概述",
            "1.4 开发周期与里程碑",
            "1.5 项目迭代历程",
        ]),
        ("二、需求说明", 4, [
            "2.1 系统角色定义",
            "2.2 功能模块图",
            "2.3 功能需求",
            "2.4 非功能需求",
            "2.5 用例分析",
        ]),
        ("三、总体设计", 11, [
            "3.1 系统架构设计",
            "3.2 功能模块结构图",
            "3.3 数据库总体设计（ER图与关系图）",
            "3.4 接口设计概述",
        ]),
        ("四、详细设计", 18, [
            "4.1 技术选型与对比分析",
            "4.2 数据库详细设计",
            "4.3 数据库对象详细说明",
            "4.4 后端详细设计",
            "4.5 前端详细设计",
            "4.6 核心业务流程设计",
            "4.7 命名规范",
            "4.8 数据库启动校验机制",
            "4.9 模块主要功能与界面截图",
            "4.10 测试与验证",
        ]),
        ("五、心得体会", 35, [
            "5.1 杨想成（学号：55230817）心得体会",
            "5.2 叶子扬（学号：55230829）心得体会",
            "5.3 王骁（学号：55230825）心得体会",
            "5.4 傅灵波（学号：55230809）心得体会",
        ]),
        ("附录", 37, [
            "A. 数据库对象统计总览",
            "B. 技术栈版本清单",
            "C. 核心API接口清单",
            "D. 项目文件结构",
        ]),
    ]

    for chapter_title, page, sub_items in toc_items:
        # 章节标题
        p = doc.add_paragraph()
        run = p.add_run(chapter_title)
        run.font.name = FONT_TITLE
        run.font.size = Pt(11)
        run.font.bold = True
        p.paragraph_format.space_before = Pt(6)
        p.paragraph_format.space_after = Pt(2)
        p.paragraph_format.line_spacing = 1.3

        # 子项
        for sub in sub_items:
            p = doc.add_paragraph()
            run = p.add_run("    " + sub)
            run.font.name = FONT_BODY
            run.font.size = Pt(10)
            p.paragraph_format.space_before = Pt(0)
            p.paragraph_format.space_after = Pt(0)
            p.paragraph_format.line_spacing = 1.2

    add_page_break(doc)


def create_chapter_1(doc):
    """第一章：软件系统开发计划概述"""
    add_heading_1(doc, "一、软件系统开发计划概述")

    # 1.1
    add_heading_2(doc, "1.1 项目背景与目标")
    add_body_text(doc, "随着高校学生消费水平的提高和闲置物品数量的增长，校园内缺乏一个统一、可信、高效的二手交易平台。学生群体在教材、数码设备、生活用品、票券等品类上存在大量闲置资源流转需求，但现有渠道（微信群、QQ群、贴吧等）信息碎片化严重，缺乏审核机制、交易保障和信用体系。")
    add_body_text(doc, "本项目旨在构建一个基于 B/S 架构的校园二手交易平台（Campus Trade），为校园学生提供安全、便捷的二手商品交易服务。系统实现商品发布、浏览、交易、评价、举报等核心功能，同时集成 AI 辅助能力，提升平台的智能化水平。管理员能够对系统进行全面管理和维护，确保平台的健康运营。")
    add_body_text(doc, "项目的核心目标包括：")
    add_bullet_list(doc, [
        "构建完整的二手商品交易闭环，覆盖发布、浏览、下单、支付、评价全流程",
        "实现买卖双方的即时通讯与议价协商功能",
        "建立多维信誉评价体系，提升交易信任度",
        "集成 DeepSeek AI 能力，提供发布助手、审核助手、客服助手等智能服务",
        "充分利用 Oracle 11g 企业级特性，打造安全可靠的数据库架构",
        "实现管理后台的全面运营能力，包括商品审核、举报处理、数据统计等",
    ])

    # 1.2
    add_heading_2(doc, "1.2 开发团队与分工")
    add_body_text(doc, "本项目采用全栈开发模式，团队成员分工明确，协作高效。具体分工如下：")
    add_table(doc,
        ["角色", "职责范围", "主要工作内容"],
        [
            ["全栈架构师", "系统架构设计、技术选型", "整体架构设计、数据库设计、API 设计、AI Agent 架构"],
            ["后端开发", "后端功能实现", "Spring Boot 服务开发、JPA 实体映射、安全配置、定时任务"],
            ["前端开发", "前端功能实现", "React 组件开发、路由设计、状态管理、SSE 实时推送"],
            ["数据库工程师", "数据库设计与优化", "Oracle 表空间设计、存储过程开发、触发器编写、索引优化"],
            ["AI 工程师", "AI 集成开发", "DeepSeek API 集成、Prompt 工程、Agent 架构设计"],
            ["测试工程师", "功能测试与验证", "功能测试、集成测试、多账号交互测试、性能验证"],
        ],
        col_widths=[3, 4, 9]
    )

    # 1.3
    add_heading_2(doc, "1.3 技术选型概述")
    add_body_text(doc, "本项目采用前后端分离架构，技术栈选型如下：")
    add_table(doc,
        ["层次", "技术", "版本", "用途"],
        [
            ["前端框架", "React", "19.2.4", "用户界面构建"],
            ["前端构建", "Vite", "8.0.0", "开发服务器与构建工具"],
            ["前端路由", "React Router DOM", "6.28.1", "单页应用路由管理"],
            ["后端框架", "Spring Boot", "3.3.4", "RESTful API 服务"],
            ["安全框架", "Spring Security", "6.x", "认证与授权"],
            ["数据访问", "Spring Data JPA", "3.x", "ORM 与数据访问"],
            ["数据库", "Oracle", "11g", "关系型数据库"],
            ["AI 集成", "DeepSeek API", "v1", "Chat Completions 接口"],
            ["实时通信", "SSE", "-", "Server-Sent Events 推送"],
            ["连接池", "HikariCP", "5.x", "数据库连接管理"],
            ["认证", "JWT (jjwt)", "0.12.x", "无状态 Token 认证"],
            ["构建工具", "Maven", "3.9.x", "后端项目构建"],
        ],
        col_widths=[3, 4, 2.5, 6.5]
    )

    add_heading_3(doc, "1.3.1 开发环境配置")
    add_body_text(doc, "本项目使用的开发环境及工具配置如下：")
    add_table(doc,
        ["配置项", "名称/版本"],
        [
            ["开发语言", "Java 17"],
            ["Web 服务器", "Apache Tomcat 9.0"],
            ["开发工具（IDE）", "IntelliJ IDEA"],
            ["数据库及版本", "Oracle 11g"],
            ["数据库管理工具", "Navicat Premium 16"],
            ["前端开发工具", "Visual Studio Code"],
            ["版本控制", "Git"],
            ["操作系统", "Windows 10/11"],
        ],
        col_widths=[5, 11]
    )

    # 1.4
    add_heading_2(doc, "1.4 开发周期与里程碑")
    add_body_text(doc, "项目开发周期为 2026年3月9日至2026年4月29日，共计约 7 周。各阶段里程碑如下：")
    add_table(doc,
        ["阶段", "时间范围", "核心目标", "关键交付物"],
        [
            ["起步阶段", "03/09 - 03/15", "基础卖货闭环", "用户注册登录、商品发布浏览、下单评价"],
            ["库存与通知", "03/16 - 03/22", "库存管理与通知", "三级库存模型、订单超时、站内通知"],
            ["平台升级", "03/23 - 03/29", "聊天与信誉体系", "聊天议价、信誉画像、求购模式"],
            ["AI 集成", "03/30 - 04/05", "AI 助手集成", "DeepSeek AI 助手、客服自动回复"],
            ["完善优化", "04/06 - 04/19", "管理后台与运维", "管理后台、运维工作台、Agent 工作台"],
            ["测试验证", "04/20 - 04/29", "功能闭环测试", "13 个测试模块、87 个测试项全部通过"],
        ],
        col_widths=[3, 3, 4, 6]
    )

    # 1.5
    add_heading_2(doc, "1.5 项目迭代历程")
    add_body_text(doc, "本项目经历了 6 周的持续迭代，从基础卖货闭环逐步演进为 AI 辅助的综合交易平台。迭代演进遵循以下原则：")
    add_bullet_list(doc, [
        "渐进式架构：从单一线条到复杂平台，每一步都有明确的业务驱动",
        "数据库先行：每次功能升级都先完善数据库对象，再开发应用层代码",
        "AI 受控集成：AI 不是万能机器人，而是按业务场景拆分的多个窄而专的助手",
        "安全边界清晰：AI 只读受控上下文，不直连数据库，不直接改业务状态",
    ])
    add_body_text(doc, "各迭代阶段的详细演进如下：")
    add_table(doc,
        ["迭代周期", "核心目标", "关键成果"],
        [
            ["第 1 周 (03/09-03/15)", "基础卖货闭环", "用户注册登录、商品发布、浏览、下单、评价、举报"],
            ["第 2 周 (03/16-03/22)", "库存、通知和商品咨询", "三级库存模型、订单超时、站内通知、商品咨询"],
            ["第 3 周 (03/23-03/29)", "数据库能力大幅升级", "聊天议价、信誉体系、求购模式、表空间分层、权限分层、审计体系、物化视图"],
            ["第 4 周 (03/30-04/05)", "结构收敛与客服体系", "统一总 Schema、客服会话模块、SSE 实时推送"],
            ["第 5 周 (04/06-04/12)", "联调与稳定化", "前后端接口统一、数据结构对齐、管理后台可视化"],
            ["第 6 周 (04/13-04/19)", "多 Agent 落地", "发布助手、客服助手、审核助手、举报审核助手、AI 自动回复"],
        ],
        col_widths=[4, 4, 8]
    )

    add_page_break(doc)


def create_chapter_2(doc):
    """第二章：需求说明"""
    add_heading_1(doc, "二、需求说明")

    # 2.1
    add_heading_2(doc, "2.1 系统角色定义")
    add_body_text(doc, "系统包含两个核心角色：普通用户（学生）和管理员。各角色的权限和职责如下：")
    add_table(doc,
        ["角色", "权限说明", "核心功能"],
        [
            ["普通用户（学生）", "注册登录、商品发布与浏览、下单交易、聊天议价、评价举报", "发布商品、浏览商品、创建订单、聊天议价、提交评价、发起举报、联系客服"],
            ["管理员", "系统管理、商品审核、举报处理、数据统计、用户管理", "商品审核、举报处理、用户角色管理、数据统计、分类管理、公告管理、客服会话"],
        ],
        col_widths=[3.5, 5.5, 7]
    )

    # 2.2
    add_heading_2(doc, "2.2 功能模块图")
    add_body_text(doc, "校园二手交易平台（Campus Trade）共包含 10 个功能模块，涵盖用户管理、商品交易、订单处理、即时通讯、信誉评价、举报处理、客服支持、系统公告、管理后台和 AI 智能助手等核心业务领域。系统功能模块结构如下：")
    add_table(doc,
        ["一级模块", "二级功能", "功能说明"],
        [
            ["用户管理模块", "用户注册", "用户名、密码、邮箱、电话注册，密码强度校验"],
            ["", "用户登录", "用户名/密码验证，JWT Token 生成"],
            ["", "个人信息管理", "修改邮箱、电话等个人信息"],
            ["", "密码修改", "旧密码验证 + 新密码设置，BCrypt 加密"],
            ["", "头像上传", "用户头像图片上传与管理"],
            ["商品管理模块", "商品发布（出售/求购）", "支持 SALE 和 WANTED 两种挂牌模式"],
            ["", "商品编辑", "修改商品标题、描述、价格、库存等信息"],
            ["", "商品下架", "卖家主动下架商品"],
            ["", "商品搜索", "关键词搜索、分类筛选、排序"],
            ["", "分类浏览", "按商品分类浏览商品列表"],
            ["订单管理模块", "创建订单", "选择商品/数量，生成订单，锁定库存"],
            ["", "订单支付", "模拟支付流程，更新订单状态"],
            ["", "订单查询", "买家/卖家视角查看订单列表"],
            ["", "订单取消", "待支付订单可直接取消，已支付订单需卖家同意"],
            ["", "确认收货", "买家确认收货，更新库存状态"],
            ["聊天议价模块", "发起聊天", "基于商品的买卖双方会话创建"],
            ["", "发送消息", "文本消息、商品卡片、议价卡片"],
            ["", "议价协商", "卖家接受/拒绝报价，接受后自动生成订单"],
            ["", "会话管理", "会话列表、已读同步、历史消息"],
            ["评价信誉模块", "发布评价", "多维评分（描述匹配度、沟通质量、守时性）"],
            ["", "查看评价", "查看商品评价和卖家评价列表"],
            ["", "信誉画像", "卖家平均评分、评价数量、评分分布"],
            ["举报处理模块", "提交举报", "选择举报原因，填写详细描述"],
            ["", "举报审核", "管理员审核举报，支持处理/驳回"],
            ["", "举报处理", "举报处理后自动下架违规商品"],
            ["客服会话模块", "智能客服", "基于 DeepSeek AI 的自动回复"],
            ["", "人工客服", "管理员人工介入客服会话"],
            ["", "会话转接", "AI 无法处理时自动转人工客服"],
            ["系统公告模块", "公告发布", "管理员发布系统公告"],
            ["", "公告置顶", "重要公告置顶显示"],
            ["", "站内通知", "订单状态变更、系统公告等通知推送"],
            ["管理后台模块", "用户管理", "用户列表、角色分配、状态管理"],
            ["", "商品审核", "待审核商品列表，审核通过/驳回"],
            ["", "订单管理", "订单列表查看与管理"],
            ["", "数据统计", "用户增长、交易趋势、热门分类统计"],
            ["", "系统配置", "分类管理、公告维护、数据库对象查看"],
            ["AI 助手模块", "发布助手", "自动润色商品标题、描述，建议价格和分类"],
            ["", "审核助手", "AI 辅助判断商品合规性，提供审核建议"],
            ["", "客服助手", "基于用户问题的智能回复，自动转人工判断"],
            ["", "商品分析", "商品信息、评价数据、交易数据综合分析"],
            ["", "卖家洞察", "卖家商品列表、评价数据、交易数据洞察分析"],
        ],
        col_widths=[3.5, 4.5, 8]
    )

    # 2.3
    add_heading_2(doc, "2.3 功能需求")

    # 2.3.1
    add_heading_3(doc, "2.3.1 用户管理模块")
    add_body_text(doc, "用户管理模块负责平台用户的全生命周期管理，包括注册、登录、资料维护和权限控制。")
    add_table(doc,
        ["功能", "描述", "技术实现"],
        [
            ["用户注册", "用户名、密码、邮箱、电话注册，密码强度校验，用户名唯一性检查", "POST /api/auth/register"],
            ["用户登录", "用户名/密码验证，JWT Token 生成，会话记录", "POST /api/auth/login"],
            ["用户退出", "Token 失效处理，会话状态更新", "POST /api/auth/logout"],
            ["资料修改", "修改邮箱、电话等个人信息", "PUT /api/auth/profile"],
            ["密码修改", "旧密码验证 + 新密码设置，BCrypt 加密存储", "PUT /api/auth/password"],
            ["权限控制", "基于角色的路由保护，管理员页面需 ADMIN 角色", "Spring Security + JWT"],
        ],
        col_widths=[2.5, 7, 6.5]
    )

    # 2.3.2
    add_heading_3(doc, "2.3.2 商品管理模块")
    add_body_text(doc, "商品管理模块是平台的核心模块，支持商品的发布、编辑、搜索、审核等全生命周期管理。")
    add_table(doc,
        ["功能", "描述", "技术实现"],
        [
            ["商品发布", "支持出售单（SALE）和求购单（WANTED）两种挂牌模式", "POST /api/products"],
            ["图片上传", "商品图片以 BLOB 格式存储在 Oracle 数据库中", "PRODUCT.PRODUCT_IMAGE (BLOB)"],
            ["库存管理", "三级库存模型：TOTAL/SOLD/RESERVED，数据库约束保障", "CK_PRODUCT_QTY_BALANCE 约束"],
            ["商品编辑", "修改商品标题、描述、价格、库存等信息", "PUT /api/products/{id}"],
            ["商品下架", "卖家主动下架商品", "PUT /api/products/{id}/offshelf"],
            ["搜索筛选", "关键词搜索、分类筛选、排序（时间/价格）", "复合索引 IDX_PRODUCT_STATUS_TIME"],
            ["管理员审核", "待审核商品列表，审核通过/驳回，审核日志记录", "POST /api/admin/products/{id}/approve"],
            ["AI 发布助手", "自动润色商品标题、描述，建议价格和分类", "DeepSeek API + JSON Schema"],
        ],
        col_widths=[2.5, 7, 6.5]
    )

    # 2.3.3
    add_heading_3(doc, "2.3.3 订单管理模块")
    add_body_text(doc, "订单管理模块实现完整的订单生命周期管理，采用有限状态机（FSM）模型确保状态流转的原子性和可追溯性。")
    add_table(doc,
        ["功能", "描述", "技术实现"],
        [
            ["订单创建", "选择商品/数量，生成订单，锁定库存（RESERVED +1）", "POST /api/orders"],
            ["订单支付", "模拟支付流程，更新订单状态为已支付", "POST /api/orders/{id}/pay"],
            ["订单取消", "待支付订单可直接取消，已支付订单需卖家同意", "POST /api/orders/{id}/cancel"],
            ["订单完成", "买家确认收货，更新库存（SOLD +1, RESERVED -1）", "POST /api/orders/{id}/complete"],
            ["超时自动取消", "定时任务扫描超时订单，自动取消并释放库存", "OrderExpirationScheduler"],
            ["订单状态日志", "记录订单创建、支付、取消、完成等状态变更历史", "ORDER_STATUS_LOG 表"],
            ["买家/卖家视角", "买家查看购买订单，卖家查看出售订单", "ORDERS.BUYER_ID / PRODUCT.SELLER_ID"],
        ],
        col_widths=[3, 6.5, 6.5]
    )

    # 2.3.4
    add_heading_3(doc, "2.3.4 聊天议价模块")
    add_body_text(doc, "聊天议价模块实现买卖双方基于商品的即时通讯功能，支持文本消息、商品卡片和议价卡片三种消息类型。")
    add_table(doc,
        ["功能", "描述", "技术实现"],
        [
            ["会话管理", "基于商品的买卖双方会话，会话列表按最后消息时间排序", "CHAT_CONVERSATION 表"],
            ["文本消息", "普通文本消息发送与接收", "CHAT_MESSAGE (TEXT)"],
            ["商品卡片", "在聊天中分享商品信息卡片", "CHAT_MESSAGE (PRODUCT_CARD)"],
            ["议价卡片", "发起报价，指定价格和数量", "CHAT_MESSAGE (OFFER_CARD)"],
            ["议价协商", "卖家接受/拒绝报价，接受后自动生成协商订单", "4 种议价状态流转"],
            ["已读同步", "消息已读状态同步", "CHAT_MESSAGE.IS_READ 字段"],
        ],
        col_widths=[2.5, 7, 6.5]
    )

    # 2.3.5
    add_heading_3(doc, "2.3.5 评价信誉模块")
    add_body_text(doc, "评价信誉模块建立多维评分体系，为交易双方提供信用参考。")
    add_table(doc,
        ["功能", "描述", "技术实现"],
        [
            ["多维评分", "描述匹配度、沟通质量、守时性（1-5 星）", "REVIEW 表三维度评分字段"],
            ["文字评价", "关联订单的文字评价", "REVIEW.COMMENT_TEXT 字段"],
            ["卖家信誉画像", "卖家平均评分、评价数量、评分分布", "SellerRatingService 聚合计算"],
            ["一人一评", "每个用户对同一商品只能评价一次", "UK_REVIEW_USER_PRODUCT 唯一约束"],
        ],
        col_widths=[3, 7, 6]
    )

    # 2.3.6
    add_heading_3(doc, "2.3.6 举报处理模块")
    add_body_text(doc, "举报处理模块为平台提供违规商品的举报和处理机制。")
    add_table(doc,
        ["功能", "描述", "技术实现"],
        [
            ["举报提交", "选择举报原因，填写详细描述", "POST /api/reports"],
            ["管理员处理", "管理员审核举报，支持处理/驳回", "POST /api/admin/reports/{id}/handle"],
            ["举报联动下架", "举报处理后自动下架违规商品", "REPORT → PRODUCT.STATUS 联动"],
            ["AI 举报审核", "AI 辅助判断举报内容，提供处理建议", "DeepSeek API + 审核助手"],
        ],
        col_widths=[3, 7, 6]
    )

    # 2.3.7
    add_heading_3(doc, "2.3.7 客服会话模块")
    add_body_text(doc, "客服会话模块提供平台级客服能力，支持 AI 自动回复与人工介入。")
    add_table(doc,
        ["功能", "描述", "技术实现"],
        [
            ["会话创建", "用户发起客服请求，分配客服会话", "SUPPORT_CONVERSATION 表"],
            ["AI 自动回复", "基于用户问题的智能回复，无法处理时转人工", "DeepSeek API + SupportAutoReplyService"],
            ["AI 优先/仅人工", "用户可选择 AI 客服优先或仅人工客服模式", "SUPPORT_CONVERSATION.AI_MODE 字段"],
            ["SSE 实时推送", "客服消息实时同步到用户端", "SseEmitter + SupportRealtimeService"],
            ["历史记录", "客服消息持久化，支持回溯", "SUPPORT_MESSAGE 表"],
        ],
        col_widths=[3, 6.5, 6.5]
    )

    # 2.3.8
    add_heading_3(doc, "2.3.8 系统公告模块")
    add_body_text(doc, "系统公告模块负责平台公告的发布与管理，以及站内通知的推送。")
    add_table(doc,
        ["功能", "描述", "技术实现"],
        [
            ["公告发布", "管理员发布系统公告，支持 CLOB 正文存储", "SYSTEM_NOTICE 表"],
            ["公告置顶", "重要公告置顶显示", "SYSTEM_NOTICE.IS_TOP 字段"],
            ["公告启停", "控制公告的显示/隐藏状态", "SYSTEM_NOTICE.IS_ACTIVE 字段"],
            ["站内通知", "订单状态变更、系统公告等通知推送", "USER_NOTIFICATION 表"],
            ["CSV 导入导出", "用户、商品、订单、举报数据的批量导入导出", "CSV 工具类"],
        ],
        col_widths=[3, 7, 6]
    )

    # 2.3.9
    add_heading_3(doc, "2.3.9 管理后台模块")
    add_body_text(doc, "管理后台模块为管理员提供全面的平台运营管理能力。")
    add_table(doc,
        ["功能", "描述", "技术实现"],
        [
            ["商品审核", "待审核商品列表，审核通过/驳回，审核日志", "AdminController + ProductAuditLog"],
            ["举报处理", "举报列表、处理操作、处理记录", "AdminController + ReportService"],
            ["用户角色管理", "用户列表、角色分配、状态管理", "AdminController + UserInfoService"],
            ["数据统计", "用户增长、交易趋势、热门分类、用户交易排行", "统计查询 + 物化视图"],
            ["数据库对象展示", "表、序列、触发器、索引、存储过程、函数、物化视图", "Oracle 数据字典查询"],
            ["分类管理", "分类增删改，商品发布基础维度", "CategoryService"],
            ["公告维护", "公告发布、置顶、启用、停用、删除", "NoticeService"],
        ],
        col_widths=[3, 6.5, 6.5]
    )

    # 2.3.10
    add_heading_3(doc, "2.3.10 AI 助手模块")
    add_body_text(doc, "AI 助手模块集成 DeepSeek Chat Completions API，提供多个受控 AI Agent 服务。采用\u201c受控 Agent\u201d架构，AI 不直接访问数据库，而是通过应用层提供的上下文进行推理。")
    add_table(doc,
        ["Agent 类型", "触发场景", "输入上下文", "输出格式"],
        [
            ["发布助手", "商品发布页", "用户输入的商品描述、分类列表", "JSON（标题、描述、建议价格、分类）"],
            ["审核助手", "商品审核", "商品标题、描述、图片信息", "JSON（审核结果、违规原因）"],
            ["客服回复助手", "客服会话", "用户问题、订单状态、商品状态", "JSON（回复文本、是否转人工）"],
            ["商品分析助手", "商品详情", "商品信息、评价数据、交易数据", "JSON（分析结论、建议）"],
            ["卖家洞察助手", "卖家主页", "卖家商品列表、评价数据、交易数据", "JSON（洞察分析、改进建议）"],
        ],
        col_widths=[3, 2.5, 5.5, 5]
    )

    # 2.4
    add_heading_2(doc, "2.4 非功能需求")
    add_body_text(doc, "除功能需求外，系统还需满足以下非功能需求：")
    add_table(doc,
        ["需求类别", "具体要求", "实现方案"],
        [
            ["安全性", "用户认证、数据加密、SQL 注入防护、XSS 防护", "JWT + BCrypt + JPA 参数化查询 + CSP 策略"],
            ["性能", "页面加载 < 2s，API 响应 < 500ms", "Oracle 索引优化、物化视图预计算、HikariCP 连接池"],
            ["可靠性", "数据一致性、事务原子性、库存不超卖", "数据库约束 + 服务层双保险、SELECT FOR UPDATE"],
            ["可维护性", "代码规范、模块清晰、文档完整", "Controller-Service-Repository 分层、命名规范"],
            ["可扩展性", "模块解耦、接口标准化", "RESTful API、前后端分离、Spring Bean 管理"],
            ["实时性", "客服消息实时推送、通知实时到达", "SSE (Server-Sent Events) 推送机制"],
            ["兼容性", "支持主流浏览器，响应式设计", "React 响应式布局、CSS 媒体查询"],
        ],
        col_widths=[2.5, 6, 7.5]
    )

    # 2.5
    add_heading_2(doc, "2.5 用例分析")
    add_body_text(doc, "系统的核心用例可归纳为以下三条业务链路：")

    add_heading_3(doc, "2.5.1 用户完整交易链路")
    add_body_text(doc, "用户从注册登录开始，经过商品浏览、下单支付、确认收货、提交评价的完整交易流程。同时支持通过聊天议价功能进行价格协商，以及通过举报功能反馈违规商品。")
    add_body_text(doc, "核心流程：注册登录 → 浏览商品 → 查看详情 → 直接下单/发起议价 → 支付 → 等待交付 → 确认完成 → 评价。")

    add_heading_3(doc, "2.5.2 管理员运营链路")
    add_body_text(doc, "管理员通过管理后台进行平台运营管理，包括商品审核、举报处理、用户管理、数据统计、客服会话等操作。AI 助手为管理员提供审核建议和客服草稿辅助。")
    add_body_text(doc, "核心流程：管理员登录 → 仪表盘概览 → 商品审核/举报处理/用户管理/客服会话/统计分析。")

    add_heading_3(doc, "2.5.3 AI Agent 协同链路")
    add_body_text(doc, "AI Agent 贯穿用户发布、管理员审核、客服回复等多个环节。发布助手帮助用户润色商品信息，审核助手为管理员提供审核建议，客服助手自动回复用户咨询。")
    add_body_text(doc, "核心流程：用户发布商品 → AI 发布助手润色 → 管理员审核（参考 AI 建议）→ 商品上架 → 买家咨询 → AI 客服自动回复 → 复杂问题转人工。")

    add_page_break(doc)


def create_chapter_3(doc):
    """第三章：总体设计"""
    add_heading_1(doc, "三、总体设计")

    # 3.1
    add_heading_2(doc, "3.1 系统架构设计")

    add_heading_3(doc, "3.1.1 整体架构图")
    add_body_text(doc, "系统采用经典的三层 B/S 架构，前端通过 HTTP/SSE 协议与后端通信，后端通过 JDBC 连接 Oracle 数据库。整体架构如下：")
    add_code_block(doc, """
┌─────────────────────────────────────────────────────────────┐
│                      浏览器 (React 19)                       │
│  HomePage │ PublishPage │ OrdersPage │ SupportPage │ AdminPage │
└────────────────────────┬────────────────────────────────────┘
                         │ HTTP / SSE
┌────────────────────────▼────────────────────────────────────┐
│                  Spring Boot 3.3.4 后端                      │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────────┐   │
│  │Controller│ │ Service  │ │Repository│ │  Security    │   │
│  │   层     │ │   层     │ │   层     │ │  (JWT+Sec)   │   │
│  └──────────┘ └──────────┘ └──────────┘ └──────────────┘   │
│  ┌──────────────────────────────────────────────────────┐   │
│  │           AI Agent 层 (DeepSeek API)                  │   │
│  │  发布助手 │ 客服助手 │ 审核助手 │ 举报审核助手 │ 运营分析 │   │
│  └──────────────────────────────────────────────────────┘   │
└────────────────────────┬────────────────────────────────────┘
                         │ JDBC (HikariCP + ojdbc8)
┌────────────────────────▼────────────────────────────────────┐
│                    Oracle 11g 数据库                         │
│  表空间 │ 用户 │ 角色 │ 表 │ 序列 │ 触发器 │ 索引 │ 视图 │   │
│  物化视图 │ 存储过程 │ 函数 │ 调度任务 │ 审计日志 │ LOB      │
└─────────────────────────────────────────────────────────────┘""")

    add_heading_3(doc, "3.1.2 前端架构")
    add_body_text(doc, "前端采用 React 19 + Vite 8 构建单页应用（SPA），使用 React Router DOM 6 实现路由管理。组件层次结构如下：")
    add_code_block(doc, """
App
├── Router (React Router v6)
│   ├── PublicRoute (未登录可访问)
│   │   ├── AuthPage (登录/注册)
│   │   └── HomePage (商品列表)
│   ├── ProtectedRoute (需登录)
│   │   ├── PublishPage (发布商品)
│   │   ├── ProductDetailPage (商品详情)
│   │   ├── OrdersPage (我的订单)
│   │   ├── MessagesPage (我的消息)
│   │   ├── ProfilePage (个人中心)
│   │   └── SupportPage (客服)
│   └── AdminRoute (需管理员权限)
│       ├── AdminPage (管理后台)
│       ├── AgentDeskPage (Agent 工作台)
│       └── OpsWorkbenchPage (运维工作台)
└── AppLayout (全局布局)
    ├── Header (导航栏)
    ├── Sidebar (侧边栏)
    └── NotificationBadge (通知徽章)""")

    add_heading_3(doc, "3.1.3 后端架构")
    add_body_text(doc, "后端采用 Spring Boot 3.3.4 框架，遵循 Controller-Service-Repository 三层架构设计。包结构如下：")
    add_code_block(doc, """
com.campus.trade
├── config              # 配置类（SecurityConfig, JwtConfig, AiConfig, DatabaseConfig）
├── controller          # 控制器层（14 个 Controller）
├── service             # 服务层（30+ 个 Service）
├── repository          # 数据访问层（18 个 Repository）
├── model               # 实体层（17 个 Entity）
├── dto                 # 数据传输对象（14 个 DTO 文件）
├── security            # 安全组件（JWT Filter, Token Provider）
├── exception           # 异常处理（ApiException, GlobalExceptionHandler）
└── scheduler           # 定时任务（OrderExpirationScheduler）""")

    add_heading_3(doc, "3.1.4 数据库架构")
    add_body_text(doc, "数据库采用 Oracle 11g，通过表空间分离、角色权限分层、审计触发器链等设计，实现企业级的数据管理能力。数据库架构包含 3 个表空间、4 个数据库用户、3 个角色、17 张业务表、17 个序列、23 个触发器、29 个索引、1 个视图、1 个物化视图、3 个存储过程、2 个函数、1 个调度任务。")

    # 3.2
    add_heading_2(doc, "3.2 功能模块结构图")
    add_body_text(doc, "系统功能模块结构如下：")
    add_code_block(doc, """
Campus Trade 校园二手交易平台
├── 前端 (React 19 + Vite)
│   ├── 认证模块 (AuthPage)
│   ├── 首页/商品模块 (HomePage, ProductDetailPage, PublishPage)
│   ├── 订单模块 (OrdersPage)
│   ├── 消息模块 (MessagesPage)
│   ├── 个人中心 (ProfilePage)
│   ├── 客服模块 (SupportPage)
│   ├── 管理后台 (AdminPage)
│   ├── Agent Desk (AgentDeskPage)
│   └── 运维工作台 (OpsWorkbenchPage)
│
├── 后端 (Spring Boot 3.3.4)
│   ├── Controller 层 (14 个 Controller)
│   ├── Service 层 (30+ 个 Service)
│   ├── Repository 层 (18 个 Repository)
│   ├── Model 层 (17 个 Entity)
│   ├── DTO 层 (14 个 DTO 文件)
│   ├── Security 层 (JWT + Spring Security)
│   └── Config 层 (安全、AI、数据库迁移、数据种子)
│
└── 数据库 (Oracle 11g)
    ├── 17 张业务表
    ├── 17 个序列
    ├── 23 个触发器
    ├── 29 个索引
    ├── 1 个视图
    ├── 1 个物化视图
    ├── 3 个存储过程
    ├── 2 个函数
    ├── 1 个调度任务
    └── 4 个数据库用户 + 3 个角色""")

    # 3.3
    add_heading_2(doc, "3.3 数据库总体设计")

    add_heading_3(doc, "3.3.1 ER 图（实体关系图）")
    add_body_text(doc, "系统核心实体关系如下图所示。ER 图展示了 17 张业务表之间的实体关系，主要包括用户、商品、订单、评价、聊天、客服、公告、审计等核心实体及其关联关系。")
    add_code_block(doc, """
┌──────────────┐       ┌──────────────┐       ┌──────────────┐
│  USER_INFO   │       │   PRODUCT    │       │   ORDERS     │
│──────────────│       │──────────────│       │──────────────│
│ PK USER_ID   │──1:N──│ PK PRODUCT_ID│       │ PK ORDER_ID  │
│    USERNAME   │       │ FK SELLER_ID │──1:N──│ FK BUYER_ID  │
│    PASSWORD   │       │ FK CATEGORY  │       │    TOTAL     │
│    EMAIL      │       │    TITLE     │       │    STATUS    │
│    PHONE      │       │    PRICE     │       │    EXPIRE_AT │
│    ROLE       │       │    IMAGE(B)  │       └──────┬───────┘
└──────┬───────┘       │    STATUS    │              │
       │               └──────┬───────┘              │
       │                      │                      │
       │               ┌──────┴───────┐       ┌──────┴───────┐
       │               │  ORDER_ITEM  │       │ORDER_STATUS  │
       │               │──────────────│       │    _LOG      │
       │               │ PK ITEM_ID   │       │──────────────│
       │               │ FK ORDER_ID  │       │ PK LOG_ID    │
       │               │ FK PRODUCT_ID│       │ FK ORDER_ID  │
       │               │    QTY,PRICE │       │    OLD_STATUS│
       │               └──────────────┘       │    NEW_STATUS│
       │                                      └──────────────┘
┌──────┴───────┐       ┌──────────────┐
│   REVIEW     │       │   REPORT     │
│──────────────│       │──────────────│
│ PK REVIEW_ID │       │ PK REPORT_ID │
│ FK USER_ID   │       │ FK REPORTER  │
│ FK PRODUCT_ID│       │ FK PRODUCT_ID│
│    RATING    │       │    REASON    │
│    COMMENT   │       │    STATUS    │
└──────────────┘       └──────────────┘

┌──────────────┐       ┌──────────────┐
│   CATEGORY   │       │USER_SESSION  │
│──────────────│       │──────────────│
│PK CATEGORY_ID│       │PK SESSION_ID │
│    NAME      │       │FK USER_ID    │
│    SORT_ORDER│       │    TOKEN     │
└──────┬───────┘       │    EXPIRE_AT │
       │               └──────────────┘
       │1:N
┌──────┴───────┐
│   PRODUCT    │
└──────────────┘

┌──────────────────┐    ┌──────────────────┐
│CHAT_CONVERSATION │    │SUPPORT_CONVERSAT.│
│──────────────────│    │──────────────────│
│PK CONVERSATION_ID│    │PK CONVERSATION_ID│
│FK PRODUCT_ID     │    │FK USER_ID        │
│FK BUYER_ID       │    │    AI_MODE       │
│    SELLER_ID     │    └────────┬─────────┘
└────────┬─────────┘             │
         │1:N            ┌──────┴─────────┐
┌────────┴─────────┐     │SUPPORT_MESSAGE │
│  CHAT_MESSAGE    │     │────────────────│
│──────────────────│     │PK MESSAGE_ID   │
│PK MESSAGE_ID     │     │FK CONVERSATION │
│FK CONVERSATION   │     │    SENDER      │
│    SENDER        │     │    CONTENT     │
│    MSG_TYPE      │     └────────────────┘
│    CONTENT       │
│    OFFER_STATUS  │
└──────────────────┘

┌──────────────────┐    ┌──────────────────┐    ┌──────────────────┐
│ SYSTEM_NOTICE    │    │USER_NOTIFICATION │    │BUSINESS_AUDIT_LOG│
│──────────────────│    │──────────────────│    │──────────────────│
│PK NOTICE_ID      │    │PK NOTIFICATION_ID│    │PK AUDIT_ID       │
│FK CREATED_BY     │    │FK USER_ID        │    │    TABLE_NAME    │
│    TITLE         │    │    TITLE         │    │    OPERATION     │
│    CONTENT(CLOB) │    │    CONTENT       │    │    OLD_DATA(CLOB)│
│    IS_TOP        │    │    IS_READ       │    │    NEW_DATA(CLOB)│
│    IS_ACTIVE     │    └──────────────────┘    └──────────────────┘
└──────────────────┘

┌──────────────────┐
│PRODUCT_AUDIT_LOG │
│──────────────────│
│PK LOG_ID         │
│FK PRODUCT_ID     │
│FK OPERATOR_ID    │
│    ACTION        │
│    REMARK        │
└──────────────────┘""")
    add_body_text(doc, "图中 PK 表示主键（Primary Key），FK 表示外键（Foreign Key），1:N 表示一对多关系，(B) 表示 BLOB 大对象字段，(C) 表示 CLOB 大对象字段。")

    add_heading_3(doc, "3.3.2 实体关系明细表")
    add_body_text(doc, "系统主要实体关系如下表所示，共包含 8 组核心一对多关系和 2 组多对多关联关系：")
    add_table(doc,
        ["序号", "父实体", "子实体", "关系类型", "外键字段", "业务含义"],
        [
            ["1", "USER_INFO", "PRODUCT", "1:N", "SELLER_ID", "用户发布商品，一个用户可发布多个商品"],
            ["2", "USER_INFO", "ORDERS", "1:N", "BUYER_ID", "用户购买订单，一个用户可创建多个订单"],
            ["3", "PRODUCT", "ORDER_ITEM", "1:N", "PRODUCT_ID", "商品订单明细，一个商品可出现在多个订单中"],
            ["4", "ORDERS", "ORDER_ITEM", "1:N", "ORDER_ID", "订单包含明细，一个订单可包含多个商品"],
            ["5", "ORDERS", "REVIEW", "1:1", "PRODUCT_ID+USER_ID", "订单评价，每个用户对同一商品只能评价一次"],
            ["6", "CATEGORY", "PRODUCT", "1:N", "CATEGORY_ID", "分类包含商品，一个分类下有多个商品"],
            ["7", "CHAT_CONVERSATION", "CHAT_MESSAGE", "1:N", "CONVERSATION_ID", "会话包含消息，一个会话有多条消息"],
            ["8", "SUPPORT_CONVERSATION", "SUPPORT_MESSAGE", "1:N", "CONVERSATION_ID", "客服会话包含消息"],
            ["9", "USER_INFO", "USER_NOTIFICATION", "1:N", "USER_ID", "用户接收通知，一个用户可有多条通知"],
            ["10", "USER_INFO", "USER_SESSION", "1:N", "USER_ID", "用户会话记录，一个用户可有多个活跃会话"],
        ],
        col_widths=[1, 3.5, 3.5, 1.5, 3.5, 4]
    )

    add_heading_3(doc, "3.3.3 数据库关系图")
    add_body_text(doc, "数据库关系图展示了 17 张表之间的外键依赖关系。箭头方向表示从子表指向父表（外键引用方向）。核心关系链路包括：")
    add_bullet_list(doc, [
        "用户链路：USER_INFO → PRODUCT（卖家）、USER_INFO → ORDERS（买家）、USER_INFO → REVIEW（评价者）",
        "交易链路：PRODUCT → ORDER_ITEM → ORDERS，形成完整的商品-订单关联",
        "聊天链路：PRODUCT → CHAT_CONVERSATION → CHAT_MESSAGE，基于商品的买卖双方通讯",
        "客服链路：USER_INFO → SUPPORT_CONVERSATION → SUPPORT_MESSAGE，用户与平台客服通讯",
        "审计链路：PRODUCT → PRODUCT_AUDIT_LOG，ORDERS → ORDER_STATUS_LOG，全局 → BUSINESS_AUDIT_LOG",
        "通知链路：USER_INFO → USER_NOTIFICATION，USER_INFO → SYSTEM_NOTICE（通过 CREATED_BY）",
    ])
    add_table(doc,
        ["表名", "主键", "外键引用", "说明"],
        [
            ["USER_INFO", "USER_ID", "—（根实体）", "用户主表，被 10 张表引用"],
            ["CATEGORY", "CATEGORY_ID", "—（根实体）", "商品分类表，被 PRODUCT 引用"],
            ["PRODUCT", "PRODUCT_ID", "SELLER_ID→USER_INFO, CATEGORY_ID→CATEGORY", "商品主表，被 5 张表引用"],
            ["ORDERS", "ORDER_ID", "BUYER_ID→USER_INFO", "订单主表，被 2 张表引用"],
            ["ORDER_ITEM", "ITEM_ID", "ORDER_ID→ORDERS, PRODUCT_ID→PRODUCT", "订单明细，双外键关联"],
            ["REVIEW", "REVIEW_ID", "USER_ID→USER_INFO, PRODUCT_ID→PRODUCT", "评价表，双外键关联"],
            ["REPORT", "REPORT_ID", "REPORTER_ID→USER_INFO, PRODUCT_ID→PRODUCT", "举报表，双外键关联"],
            ["USER_SESSION", "SESSION_ID", "USER_ID→USER_INFO", "会话表，单外键关联"],
            ["PRODUCT_AUDIT_LOG", "LOG_ID", "PRODUCT_ID→PRODUCT, OPERATOR_ID→USER_INFO", "商品审核日志"],
            ["ORDER_STATUS_LOG", "LOG_ID", "ORDER_ID→ORDERS, OPERATOR_ID→USER_INFO", "订单状态日志"],
            ["CHAT_CONVERSATION", "CONVERSATION_ID", "PRODUCT_ID→PRODUCT, BUYER_ID→USER_INFO", "聊天会话表"],
            ["CHAT_MESSAGE", "MESSAGE_ID", "CONVERSATION_ID→CHAT_CONVERSATION", "聊天消息表"],
            ["SUPPORT_CONVERSATION", "CONVERSATION_ID", "USER_ID→USER_INFO", "客服会话表"],
            ["SUPPORT_MESSAGE", "MESSAGE_ID", "CONVERSATION_ID→SUPPORT_CONVERSATION", "客服消息表"],
            ["SYSTEM_NOTICE", "NOTICE_ID", "CREATED_BY→USER_INFO", "系统公告表"],
            ["USER_NOTIFICATION", "NOTIFICATION_ID", "USER_ID→USER_INFO", "用户通知表"],
            ["BUSINESS_AUDIT_LOG", "AUDIT_ID", "—（独立审计表）", "业务审计日志表"],
        ],
        col_widths=[3.5, 2.5, 5.5, 4.5]
    )

    add_heading_3(doc, "3.3.4 数据库表结构总览")
    add_body_text(doc, "系统共设计 17 张业务表，覆盖用户、商品、订单、评价、举报、聊天、客服、公告、通知、审计等全部业务领域：")
    add_table(doc,
        ["表名", "主键", "外键", "说明"],
        [
            ["USER_INFO", "USER_ID", "-", "用户主表，含用户名、密码、邮箱、电话、角色"],
            ["CATEGORY", "CATEGORY_ID", "-", "商品分类表"],
            ["PRODUCT", "PRODUCT_ID", "SELLER_ID→USER_INFO, CATEGORY_ID→CATEGORY", "统一挂牌表（出售/求购），含库存、图片(BLOB)、审核状态"],
            ["ORDERS", "ORDER_ID", "BUYER_ID→USER_INFO", "订单主表，含总价、状态、过期时间"],
            ["ORDER_ITEM", "ITEM_ID", "ORDER_ID→ORDERS, PRODUCT_ID→PRODUCT", "订单明细，含数量、单价"],
            ["REVIEW", "REVIEW_ID", "USER_ID→USER_INFO, PRODUCT_ID→PRODUCT", "评价表，含多维评分（描述/沟通/守时）"],
            ["REPORT", "REPORT_ID", "REPORTER_ID→USER_INFO, PRODUCT_ID→PRODUCT", "举报表，含原因、处理状态"],
            ["USER_SESSION", "SESSION_ID", "USER_ID→USER_INFO", "用户会话表，含 Token、过期时间、状态"],
            ["PRODUCT_AUDIT_LOG", "LOG_ID", "PRODUCT_ID→PRODUCT, OPERATOR_ID→USER_INFO", "商品审核日志"],
            ["ORDER_STATUS_LOG", "LOG_ID", "ORDER_ID→ORDERS, OPERATOR_ID→USER_INFO", "订单状态日志"],
            ["CHAT_CONVERSATION", "CONVERSATION_ID", "PRODUCT_ID→PRODUCT, BUYER_ID→USER_INFO", "聊天会话表"],
            ["CHAT_MESSAGE", "MESSAGE_ID", "CONVERSATION_ID→CHAT_CONVERSATION", "聊天消息表，支持文本/商品卡/议价卡"],
            ["SUPPORT_CONVERSATION", "CONVERSATION_ID", "USER_ID→USER_INFO", "客服会话表"],
            ["SUPPORT_MESSAGE", "MESSAGE_ID", "CONVERSATION_ID→SUPPORT_CONVERSATION", "客服消息表"],
            ["SYSTEM_NOTICE", "NOTICE_ID", "CREATED_BY→USER_INFO", "系统公告表，含 CLOB 正文"],
            ["USER_NOTIFICATION", "NOTIFICATION_ID", "USER_ID→USER_INFO", "用户通知表"],
            ["BUSINESS_AUDIT_LOG", "AUDIT_ID", "-", "业务审计日志表，含 CLOB 变更前后数据"],
        ],
        col_widths=[3.5, 2.5, 5, 5]
    )

    add_heading_3(doc, "3.3.5 表空间与用户角色")
    add_body_text(doc, "数据库采用 3 个表空间实现物理存储分离，4 个数据库用户实现权限分层：")
    add_table(doc,
        ["表空间名称", "用途", "初始大小"],
        [
            ["CAMPUS_TRADE_DATA", "业务数据存储", "256M"],
            ["CAMPUS_TRADE_IDX", "索引存储", "128M"],
            ["CAMPUS_TRADE_LOB", "大对象（BLOB/CLOB）存储", "256M"],
        ],
        col_widths=[5, 5, 3]
    )
    add_table(doc,
        ["用户名", "角色", "权限说明"],
        [
            ["CAMPUS_TRADE_APP", "应用用户", "完整 DDL/DML 权限，用于开发和建表"],
            ["CAMPUS_TRADE_RUNTIME", "运行时用户", "仅 DML 权限，用于生产运行"],
            ["CAMPUS_TRADE_READONLY", "只读用户", "仅 SELECT 权限，用于报表查询"],
            ["CAMPUS_TRADE_AUDITOR", "审计用户", "审计日志查询权限"],
        ],
        col_widths=[5, 3, 8]
    )

    add_heading_3(doc, "3.3.6 数据库对象清单")
    add_table(doc,
        ["对象类型", "数量", "说明"],
        [
            ["表", "17", "覆盖用户、商品、订单、评价、举报、聊天、客服、公告、通知、审计"],
            ["序列", "17", "每张表对应一个序列，NOCACHE 保证连续性"],
            ["触发器", "23", "含主键自增触发器、审计触发器、业务规则触发器"],
            ["索引", "29", "覆盖商品检索、订单筛选、举报状态、会话列表、日志查询"],
            ["视图", "1", "HOT_PRODUCTS 热门商品统计视图"],
            ["物化视图", "1", "MV_USER_TRADE_SNAPSHOT 用户交易快照"],
            ["存储过程", "3", "user_total_trade、write_business_audit_log、refresh_user_trade_snapshot"],
            ["函数", "2", "fn_audit_escape、fn_product_available_qty"],
            ["调度任务", "1", "JOB_REFRESH_TRADE_SNAPSHOT 定时刷新物化视图"],
            ["大对象", "2", "PRODUCT.PRODUCT_IMAGE (BLOB)、SYSTEM_NOTICE.CONTENT (CLOB)"],
        ],
        col_widths=[2.5, 1.5, 12]
    )

    # 3.4
    add_heading_2(doc, "3.4 接口设计概述")
    add_body_text(doc, "系统采用 RESTful API 设计风格，所有接口统一以 /api 为前缀。主要接口模块包括：")
    add_table(doc,
        ["模块", "接口前缀", "主要接口", "说明"],
        [
            ["认证", "/api/auth", "register, login, profile, password", "用户注册登录与资料管理"],
            ["商品", "/api/products", "列表、详情、发布、编辑、下架", "商品全生命周期管理"],
            ["订单", "/api/orders", "创建、支付、取消、完成", "订单状态流转"],
            ["聊天", "/api/chat", "会话列表、消息发送、报价接受", "买卖双方即时通讯"],
            ["客服", "/api/support", "SSE 连接、消息发送", "平台客服会话"],
            ["评价", "/api/reviews", "提交评价", "多维评分与评论"],
            ["举报", "/api/reports", "提交举报", "违规商品举报"],
            ["管理", "/api/admin", "用户管理、商品审核、举报处理、统计", "管理后台功能"],
            ["AI", "/api/ai", "发布助手、客服助手、审核助手", "AI Agent 服务"],
        ],
        col_widths=[2, 3, 5.5, 5.5]
    )

    add_page_break(doc)


def create_chapter_4(doc):
    """第四章：详细设计"""
    add_heading_1(doc, "四、详细设计")

    # 4.1
    add_heading_2(doc, "4.1 技术选型与对比分析")

    add_heading_3(doc, "4.1.1 Oracle vs MySQL 对比分析")
    add_body_text(doc, "本项目选择 Oracle 11g 而非 MySQL，主要基于以下维度的对比分析：")
    add_table(doc,
        ["维度", "Oracle 11g", "MySQL 8.0", "本项目体现"],
        [
            ["PL/SQL 存储过程", "原生支持 Packages、存储过程、函数", "存储过程功能有限", "user_total_trade 存储过程在数据库层计算用户累计交易额"],
            ["高级数据模型", "支持 BLOB/CLOB 原生存储", "大对象处理能力弱", "BLOB 存储商品图片、CLOB 存储公告正文和审计日志"],
            ["一致性与并发", "MVCC + SELECT FOR UPDATE", "InnoDB 支持 MVCC", "订单超时调度器配合 Oracle 事务机制保证原子性"],
            ["安全性", "VPD 行级权限、细粒度审计", "权限模型相对简单", "4 个独立数据库用户 + 3 个角色实现权限分层"],
            ["表空间管理", "支持数据/索引/LOB 表空间分离", "不支持表空间概念", "CAMPUS_TRADE_DATA/IDX/LOB 三个表空间"],
            ["物化视图", "原生支持物化视图及增量刷新", "不支持物化视图", "MV_USER_TRADE_SNAPSHOT + 定时刷新任务"],
        ],
        col_widths=[3, 4, 3.5, 5.5]
    )

    # 4.2
    add_heading_2(doc, "4.2 数据库详细设计")

    add_heading_3(doc, "4.2.1 核心表结构设计")
    add_body_text(doc, "以 USER_INFO 表和 PRODUCT 表为例，展示核心表的结构设计：")
    add_body_text(doc, "USER_INFO 表是用户主表，存储用户的基本信息、认证信息和角色信息。主键由 USER_SEQ 序列生成，通过 TRG_USER_INFO_INSERT 触发器自动赋值。密码字段使用 BCrypt 加密存储，角色字段通过 CHECK 约束限制为 USER 或 ADMIN。")
    add_body_text(doc, "PRODUCT 表是商品主表，统一存储出售单和求购单。通过 LISTING_TYPE 字段区分出售（SALE）和求购（WANTED），通过三级库存字段（TOTAL_QUANTITY、SOLD_QUANTITY、RESERVED_QUANTITY）管理库存，通过 PRODUCT_IMAGE 字段（BLOB）存储商品图片。")

    add_heading_3(doc, "4.2.2 约束设计")
    add_body_text(doc, "本项目通过 15+ 个检查约束，将核心业务规则直接固化在数据库层：")
    add_table(doc,
        ["约束名称", "约束类型", "约束内容", "业务意义"],
        [
            ["CK_USER_ROLE", "CHECK", "ROLE IN ('USER', 'ADMIN')", "限制用户角色"],
            ["CK_PRODUCT_STATUS", "CHECK", "STATUS IN ('待审核','在售','已售','下架','已驳回')", "限制商品状态"],
            ["CK_PRODUCT_LISTING_TYPE", "CHECK", "LISTING_TYPE IN ('SALE', 'WANTED')", "限制挂牌类型"],
            ["CK_PRODUCT_QTY_BALANCE", "CHECK", "SOLD+RESERVED <= TOTAL", "库存平衡保障"],
            ["CK_ORDER_STATUS", "CHECK", "ORDER_STATUS IN ('待支付','已支付','已完成','已取消')", "限制订单状态"],
            ["CK_REVIEW_RATING", "CHECK", "评分 BETWEEN 1 AND 5", "评分范围限制"],
            ["CK_REPORT_STATUS", "CHECK", "HANDLE_STATUS IN ('待处理','已处理','已驳回')", "限制举报状态"],
            ["CK_CHAT_MSG_TYPE", "CHECK", "MESSAGE_TYPE IN ('TEXT','PRODUCT_CARD','OFFER_CARD','SYSTEM')", "限制消息类型"],
            ["CK_CHAT_MSG_OFFER_STATUS", "CHECK", "OFFER_STATUS IN ('PENDING','ACCEPTED','REJECTED','SUPERSEDED')", "限制议价状态"],
        ],
        col_widths=[4, 2, 5, 5]
    )

    add_heading_3(doc, "4.2.3 触发器设计")
    add_body_text(doc, "系统共设计 23 个触发器，分为三类：")
    add_bullet_list(doc, [
        "主键自增触发器（17 个）：每张业务表对应一个 BEFORE INSERT 触发器，自动从序列获取主键值",
        "审计触发器（4 个）：对 USER_INFO、PRODUCT、ORDERS、SYSTEM_NOTICE 表的 INSERT/UPDATE/DELETE 操作自动记录审计日志",
        "业务规则触发器（2 个）：商品状态变更时自动记录审核日志，订单状态变更时自动记录状态日志",
    ])
    add_body_text(doc, "审计触发器链路：表变更 → AFTER INSERT/UPDATE/DELETE 触发器 → fn_audit_escape() 函数转义 → write_business_audit_log() 存储过程 → BUSINESS_AUDIT_LOG 表。")

    add_heading_3(doc, "4.2.4 索引设计")
    add_body_text(doc, "系统共设计 29 个索引，覆盖高频查询场景。索引类型包括：")
    add_table(doc,
        ["索引类型", "应用场景", "示例", "性能提升"],
        [
            ["B-Tree 索引", "主键查询、外键关联", "IDX_PRODUCT_SELLER", "O(n) → O(log n)"],
            ["复合索引", "多条件组合查询", "IDX_PRODUCT_STATUS_TIME", "避免排序操作"],
            ["函数索引", "不区分大小写查询", "UPPER(USERNAME)", "避免全表扫描"],
            ["位图索引", "低基数字段", "订单状态、商品状态", "组合查询 5-10x"],
        ],
        col_widths=[3, 4, 5, 4]
    )

    add_heading_3(doc, "4.2.5 视图与物化视图")
    add_body_text(doc, "HOT_PRODUCTS 视图：统计热门商品，基于订单数量和评价数据计算商品热度。")
    add_body_text(doc, "MV_USER_TRADE_SNAPSHOT 物化视图：预计算用户交易快照，包含用户订单总数、交易总额、发布商品数等聚合数据。通过 JOB_REFRESH_TRADE_SNAPSHOT 调度任务每小时自动刷新，平衡数据实时性与系统负载。")

    add_heading_3(doc, "4.2.6 存储过程与函数")
    add_body_text(doc, "系统包含 3 个存储过程和 2 个函数：")
    add_table(doc,
        ["对象名称", "类型", "功能说明"],
        [
            ["user_total_trade", "存储过程", "计算用户累计交易额，减少网络往返"],
            ["write_business_audit_log", "存储过程", "统一写入审计日志，避免应用层重复代码"],
            ["refresh_user_trade_snapshot", "存储过程", "刷新用户交易快照物化视图"],
            ["fn_audit_escape", "函数", "审计数据特殊字符转义"],
            ["fn_product_available_qty", "函数", "计算商品可用库存数量"],
        ],
        col_widths=[5, 2.5, 8.5]
    )

    add_heading_3(doc, "4.2.7 审计链设计")
    add_body_text(doc, "本项目通过触发器实现了完整的数据库层审计链路。审计日志以 JSON 格式存储变更前后的数据，使用 CLOB 字段保存，支持大容量数据记录。审计日志只有 INSERT 权限，确保数据的不可篡改性。")

    add_heading_3(doc, "4.2.8 高级特性应用")
    add_body_text(doc, "本项目还应用了以下 Oracle 高级特性：")
    add_bullet_list(doc, [
        "Flashback 闪回技术：支持数据误删快速恢复和历史状态查询，恢复时间可达秒级",
        "Advanced Queuing (AQ)：实现异步消息处理，解耦核心业务流程",
        "VPD 行级权限控制：确保用户只能访问自己的数据，管理员不受限制",
        "DBMS_SCHEDULER：定时刷新物化视图，每小时自动执行",
    ])

    # 4.3
    add_heading_2(doc, "4.3 数据库对象详细说明")
    add_body_text(doc, "本节对系统中所有 Oracle 数据库对象进行详细说明，包括序列、触发器、索引、视图、物化视图、存储过程、函数和调度任务。")

    add_heading_3(doc, "4.3.1 序列（Sequences）")
    add_body_text(doc, "系统共创建 17 个序列，每张业务表对应一个序列用于主键自增。序列采用 NOCACHE 模式，保证主键值的连续性。序列通过 BEFORE INSERT 触发器自动调用，应用层无需手动指定主键值。")
    add_table(doc,
        ["序列名称", "所属表", "起始值", "增量", "说明"],
        [
            ["USER_SEQ", "USER_INFO", "1", "1", "用户主键序列"],
            ["CATEGORY_SEQ", "CATEGORY", "1", "1", "分类主键序列"],
            ["PRODUCT_SEQ", "PRODUCT", "1", "1", "商品主键序列"],
            ["ORDER_SEQ", "ORDERS", "1", "1", "订单主键序列"],
            ["ORDER_ITEM_SEQ", "ORDER_ITEM", "1", "1", "订单明细主键序列"],
            ["REVIEW_SEQ", "REVIEW", "1", "1", "评价主键序列"],
            ["REPORT_SEQ", "REPORT", "1", "1", "举报主键序列"],
            ["SESSION_SEQ", "USER_SESSION", "1", "1", "会话主键序列"],
            ["PRODUCT_AUDIT_SEQ", "PRODUCT_AUDIT_LOG", "1", "1", "商品审核日志主键序列"],
            ["ORDER_STATUS_LOG_SEQ", "ORDER_STATUS_LOG", "1", "1", "订单状态日志主键序列"],
            ["CHAT_CONV_SEQ", "CHAT_CONVERSATION", "1", "1", "聊天会话主键序列"],
            ["CHAT_MSG_SEQ", "CHAT_MESSAGE", "1", "1", "聊天消息主键序列"],
            ["SUPPORT_CONV_SEQ", "SUPPORT_CONVERSATION", "1", "1", "客服会话主键序列"],
            ["SUPPORT_MSG_SEQ", "SUPPORT_MESSAGE", "1", "1", "客服消息主键序列"],
            ["NOTICE_SEQ", "SYSTEM_NOTICE", "1", "1", "公告主键序列"],
            ["NOTIFICATION_SEQ", "USER_NOTIFICATION", "1", "1", "通知主键序列"],
            ["AUDIT_SEQ", "BUSINESS_AUDIT_LOG", "1", "1", "审计日志主键序列"],
        ],
        col_widths=[3.5, 4, 1.5, 1, 6]
    )

    add_heading_3(doc, "4.3.2 触发器（Triggers）")
    add_body_text(doc, "系统共创建 23 个触发器，分为三类：主键自增触发器（17 个）、审计触发器（4 个）和业务规则触发器（2 个）。")
    add_table(doc,
        ["触发器名称", "所属表", "触发时机", "类型", "功能说明"],
        [
            ["TRG_USER_INFO_INSERT", "USER_INFO", "BEFORE INSERT", "主键自增", "自动从 USER_SEQ 获取主键"],
            ["TRG_CATEGORY_INSERT", "CATEGORY", "BEFORE INSERT", "主键自增", "自动从 CATEGORY_SEQ 获取主键"],
            ["TRG_PRODUCT_INSERT", "PRODUCT", "BEFORE INSERT", "主键自增", "自动从 PRODUCT_SEQ 获取主键"],
            ["TRG_ORDER_INSERT", "ORDERS", "BEFORE INSERT", "主键自增", "自动从 ORDER_SEQ 获取主键"],
            ["TRG_ORDER_ITEM_INSERT", "ORDER_ITEM", "BEFORE INSERT", "主键自增", "自动从 ORDER_ITEM_SEQ 获取主键"],
            ["TRG_REVIEW_INSERT", "REVIEW", "BEFORE INSERT", "主键自增", "自动从 REVIEW_SEQ 获取主键"],
            ["TRG_REPORT_INSERT", "REPORT", "BEFORE INSERT", "主键自增", "自动从 REPORT_SEQ 获取主键"],
            ["TRG_SESSION_INSERT", "USER_SESSION", "BEFORE INSERT", "主键自增", "自动从 SESSION_SEQ 获取主键"],
            ["TRG_PAL_INSERT", "PRODUCT_AUDIT_LOG", "BEFORE INSERT", "主键自增", "自动从 PRODUCT_AUDIT_SEQ 获取主键"],
            ["TRG_OSL_INSERT", "ORDER_STATUS_LOG", "BEFORE INSERT", "主键自增", "自动从 ORDER_STATUS_LOG_SEQ 获取主键"],
            ["TRG_CC_INSERT", "CHAT_CONVERSATION", "BEFORE INSERT", "主键自增", "自动从 CHAT_CONV_SEQ 获取主键"],
            ["TRG_CM_INSERT", "CHAT_MESSAGE", "BEFORE INSERT", "主键自增", "自动从 CHAT_MSG_SEQ 获取主键"],
            ["TRG_SC_INSERT", "SUPPORT_CONVERSATION", "BEFORE INSERT", "主键自增", "自动从 SUPPORT_CONV_SEQ 获取主键"],
            ["TRG_SM_INSERT", "SUPPORT_MESSAGE", "BEFORE INSERT", "主键自增", "自动从 SUPPORT_MSG_SEQ 获取主键"],
            ["TRG_NOTICE_INSERT", "SYSTEM_NOTICE", "BEFORE INSERT", "主键自增", "自动从 NOTICE_SEQ 获取主键"],
            ["TRG_NOTIFICATION_INSERT", "USER_NOTIFICATION", "BEFORE INSERT", "主键自增", "自动从 NOTIFICATION_SEQ 获取主键"],
            ["TRG_AUDIT_INSERT", "BUSINESS_AUDIT_LOG", "BEFORE INSERT", "主键自增", "自动从 AUDIT_SEQ 获取主键"],
            ["TRG_USER_AUDIT", "USER_INFO", "AFTER INSERT/UPDATE/DELETE", "审计", "记录用户表变更到审计日志"],
            ["TRG_PRODUCT_AUDIT", "PRODUCT", "AFTER INSERT/UPDATE/DELETE", "审计", "记录商品表变更到审计日志"],
            ["TRG_ORDER_AUDIT", "ORDERS", "AFTER INSERT/UPDATE/DELETE", "审计", "记录订单表变更到审计日志"],
            ["TRG_NOTICE_AUDIT", "SYSTEM_NOTICE", "AFTER INSERT/UPDATE/DELETE", "审计", "记录公告表变更到审计日志"],
            ["TRG_PRODUCT_STATUS_LOG", "PRODUCT", "AFTER UPDATE", "业务规则", "商品状态变更时记录审核日志"],
            ["TRG_ORDER_STATUS_LOG", "ORDERS", "AFTER UPDATE", "业务规则", "订单状态变更时记录状态日志"],
        ],
        col_widths=[3.5, 3, 3.5, 2, 4]
    )

    add_heading_3(doc, "4.3.3 索引（Indexes）")
    add_body_text(doc, "系统共创建 29 个索引，覆盖商品检索、订单筛选、会话查询、通知查询、审计日志查询等高频场景。索引类型包括 B-Tree 索引、复合索引、函数索引等。")
    add_table(doc,
        ["索引名称", "所属表", "索引列", "类型", "用途"],
        [
            ["IDX_PRODUCT_SELLER", "PRODUCT", "SELLER_ID", "B-Tree", "按卖家查询商品"],
            ["IDX_PRODUCT_CATEGORY", "PRODUCT", "CATEGORY_ID", "B-Tree", "按分类查询商品"],
            ["IDX_PRODUCT_STATUS_TIME", "PRODUCT", "STATUS, CREATED_AT", "复合", "商品列表筛选排序"],
            ["IDX_PRODUCT_LISTING_TYPE", "PRODUCT", "LISTING_TYPE", "B-Tree", "区分出售/求购"],
            ["IDX_ORDERS_BUYER", "ORDERS", "BUYER_ID", "B-Tree", "买家订单查询"],
            ["IDX_ORDERS_STATUS", "ORDERS", "ORDER_STATUS", "B-Tree", "订单状态筛选"],
            ["IDX_ORDERS_BUYER_STATUS", "ORDERS", "BUYER_ID, ORDER_STATUS", "复合", "买家按状态查订单"],
            ["IDX_ORDER_ITEM_ORDER", "ORDER_ITEM", "ORDER_ID", "B-Tree", "订单明细查询"],
            ["IDX_ORDER_ITEM_PRODUCT", "ORDER_ITEM", "PRODUCT_ID", "B-Tree", "商品关联订单"],
            ["IDX_REVIEW_PRODUCT", "REVIEW", "PRODUCT_ID", "B-Tree", "商品评价查询"],
            ["IDX_REVIEW_USER", "REVIEW", "USER_ID", "B-Tree", "用户评价查询"],
            ["IDX_REPORT_STATUS", "REPORT", "HANDLE_STATUS", "B-Tree", "举报状态筛选"],
            ["IDX_REPORT_PRODUCT", "REPORT", "PRODUCT_ID", "B-Tree", "商品举报查询"],
            ["IDX_SESSION_USER", "USER_SESSION", "USER_ID", "B-Tree", "用户会话查询"],
            ["IDX_SESSION_TOKEN", "USER_SESSION", "TOKEN", "B-Tree", "Token 验证"],
            ["IDX_PAL_PRODUCT", "PRODUCT_AUDIT_LOG", "PRODUCT_ID", "B-Tree", "商品审核日志"],
            ["IDX_OSL_ORDER", "ORDER_STATUS_LOG", "ORDER_ID", "B-Tree", "订单状态日志"],
            ["IDX_CC_PRODUCT", "CHAT_CONVERSATION", "PRODUCT_ID", "B-Tree", "商品关联会话"],
            ["IDX_CC_BUYER", "CHAT_CONVERSATION", "BUYER_ID", "B-Tree", "买家会话查询"],
            ["IDX_CC_LAST_MSG", "CHAT_CONVERSATION", "LAST_MESSAGE_AT", "B-Tree", "会话列表排序"],
            ["IDX_CM_CONVERSATION", "CHAT_MESSAGE", "CONVERSATION_ID", "B-Tree", "会话消息查询"],
            ["IDX_CM_READ", "CHAT_MESSAGE", "IS_READ", "B-Tree", "未读消息查询"],
            ["IDX_SC_USER", "SUPPORT_CONVERSATION", "USER_ID", "B-Tree", "用户客服会话"],
            ["IDX_SM_CONVERSATION", "SUPPORT_MESSAGE", "CONVERSATION_ID", "B-Tree", "客服消息查询"],
            ["IDX_NOTICE_ACTIVE", "SYSTEM_NOTICE", "IS_ACTIVE, IS_TOP", "复合", "公告列表查询"],
            ["IDX_NOTICE_TIME", "SYSTEM_NOTICE", "CREATED_AT", "B-Tree", "公告时间排序"],
            ["IDX_NOTIFICATION_USER", "USER_NOTIFICATION", "USER_ID", "B-Tree", "用户通知查询"],
            ["IDX_NOTIFICATION_READ", "USER_NOTIFICATION", "IS_READ", "B-Tree", "未读通知查询"],
            ["IDX_AUDIT_TABLE", "BUSINESS_AUDIT_LOG", "TABLE_NAME, CREATED_AT", "复合", "审计日志查询"],
        ],
        col_widths=[3.5, 3.5, 3.5, 1.5, 4]
    )

    add_heading_3(doc, "4.3.4 视图（Views）")
    add_body_text(doc, "系统创建了 1 个视图 HOT_PRODUCTS，用于统计热门商品排行。该视图基于订单数量和评价数据计算商品热度，为首页推荐和管理后台数据统计提供支持。")
    add_table(doc,
        ["视图名称", "基表", "核心逻辑", "用途"],
        [
            ["HOT_PRODUCTS", "PRODUCT, ORDER_ITEM, REVIEW", "按商品统计订单数量和平均评分，按热度排序", "首页热门商品推荐、管理后台数据统计"],
        ],
        col_widths=[3.5, 4, 5, 3.5]
    )

    add_heading_3(doc, "4.3.5 物化视图（Materialized Views）")
    add_body_text(doc, "系统创建了 1 个物化视图 MV_USER_TRADE_SNAPSHOT，用于预计算用户交易快照。物化视图包含用户订单总数、交易总额、发布商品数等聚合数据，通过定时任务每小时自动刷新，平衡数据实时性与系统负载。")
    add_table(doc,
        ["物化视图名称", "基表", "聚合字段", "刷新策略", "用途"],
        [
            ["MV_USER_TRADE_SNAPSHOT", "USER_INFO, ORDERS, PRODUCT", "订单总数、交易总额、发布商品数", "每小时自动刷新", "管理后台用户交易统计、卖家洞察"],
        ],
        col_widths=[4, 3.5, 3.5, 2.5, 2.5]
    )

    add_heading_3(doc, "4.3.6 存储过程（Stored Procedures）")
    add_body_text(doc, "系统包含 3 个存储过程，将复杂业务逻辑下沉至数据库层，减少网络 I/O 开销：")
    add_table(doc,
        ["存储过程名称", "参数", "功能说明", "调用场景"],
        [
            ["user_total_trade", "p_user_id IN, p_total OUT", "计算指定用户的累计交易总额", "管理后台用户统计、卖家洞察"],
            ["write_business_audit_log", "p_table, p_op, p_old, p_new", "统一写入业务审计日志", "审计触发器链路调用"],
            ["refresh_user_trade_snapshot", "无参数", "手动刷新用户交易快照物化视图", "定时任务调用、手动触发"],
        ],
        col_widths=[4, 3.5, 4.5, 4]
    )

    add_heading_3(doc, "4.3.7 函数（Functions）")
    add_body_text(doc, "系统包含 2 个函数，提供可复用的数据库层计算能力：")
    add_table(doc,
        ["函数名称", "参数", "返回类型", "功能说明"],
        [
            ["fn_audit_escape", "p_text IN CLOB", "CLOB", "对审计数据中的特殊字符进行转义，防止 JSON 格式破坏"],
            ["fn_product_available_qty", "p_product_id IN NUMBER", "NUMBER", "计算商品可用库存数量（TOTAL - SOLD - RESERVED）"],
        ],
        col_widths=[4, 3.5, 2, 6.5]
    )

    add_heading_3(doc, "4.3.8 调度任务（Scheduler Jobs）")
    add_body_text(doc, "系统创建了 1 个调度任务，用于定时刷新物化视图：")
    add_table(doc,
        ["任务名称", "执行频率", "调用对象", "功能说明"],
        [
            ["JOB_REFRESH_TRADE_SNAPSHOT", "每小时执行一次", "refresh_user_trade_snapshot 存储过程", "定时刷新用户交易快照物化视图，确保统计数据的时效性"],
        ],
        col_widths=[4.5, 3, 4.5, 4]
    )

    # 4.4
    add_heading_2(doc, "4.4 后端详细设计")

    add_heading_3(doc, "4.4.1 分层架构设计")
    add_body_text(doc, "后端采用 Controller-Service-Repository 三层架构，各层职责明确：")
    add_table(doc,
        ["层次", "职责", "主要组件", "数量"],
        [
            ["Controller 层", "接收请求、参数校验、返回响应", "AuthController, ProductController, OrderController 等", "14 个"],
            ["Service 层", "业务逻辑处理、事务管理", "AuthService, ProductService, OrderService 等", "30+ 个"],
            ["Repository 层", "数据访问、查询封装", "UserInfoRepository, ProductRepository 等", "18 个"],
            ["Model 层", "实体定义、JPA 映射", "UserInfo, Product, TradeOrder 等", "17 个"],
            ["DTO 层", "数据传输对象、请求/响应封装", "AuthDtos, ProductDtos, OrderDtos 等", "14 个"],
        ],
        col_widths=[2.5, 4, 6, 2]
    )

    add_heading_3(doc, "4.4.2 Oracle 集成设计")
    add_body_text(doc, "Spring Boot 与 Oracle 的集成通过以下配置实现：")
    add_bullet_list(doc, [
        "HikariCP 连接池：Spring Boot 3 默认使用 HikariCP，提供高性能连接管理",
        "DDL 禁用：ddl-auto: none 确保数据库结构由 SQL 脚本控制，而非 Hibernate 自动生成",
        "LOB 处理：non_contextual_creation: true 解决 Oracle LOB 字段的 Hibernate 兼容性问题",
        "序列映射：使用 Oracle 序列生成主键，allocationSize = 1 保证与数据库触发器兼容",
    ])

    add_heading_3(doc, "4.4.3 安全设计")
    add_body_text(doc, "安全设计采用 JWT 无状态认证 + Spring Security 方法级权限控制的方案：")
    add_body_text(doc, "请求处理流程：请求 → JWT Filter → 验证 Token → 提取用户信息 → Spring Security Context → @PreAuthorize 权限检查 → 方法执行。")
    add_bullet_list(doc, [
        "JWT 无状态认证：Token 包含用户 ID、角色、过期时间，服务端不保存会话状态",
        "密码加密：使用 BCrypt 算法加密存储，防止密码泄露",
        "会话管理：USER_SESSION 表记录活跃会话，支持强制下线",
        "SQL 注入防护：使用 JPA 参数化查询，禁止拼接 SQL",
    ])

    add_heading_3(doc, "4.4.4 状态机设计")
    add_body_text(doc, "订单状态机采用有限状态机（FSM）模型，确保状态流转的原子性和可追溯性。状态流转规则如下：")
    add_table(doc,
        ["动作", "前置状态", "后置状态", "执行者", "库存影响"],
        [
            ["创建订单", "-", "待支付", "买家", "RESERVED +1"],
            ["支付", "待支付", "已支付", "买家", "无变化"],
            ["标记交付", "已支付", "已支付（状态不变）", "卖家", "无变化"],
            ["确认完成", "已支付+已交付", "已完成", "买家", "SOLD +1, RESERVED -1"],
            ["取消（待支付）", "待支付", "已取消", "买家/系统", "RESERVED -1"],
            ["申请取消", "已支付", "已支付（状态不变）", "买家", "无变化"],
            ["同意取消", "已支付+有申请", "已取消", "卖家", "RESERVED -1"],
            ["超时自动取消", "待支付+超时", "已取消", "系统", "RESERVED -1"],
        ],
        col_widths=[3, 3, 3.5, 2, 4.5]
    )

    add_heading_3(doc, "4.4.5 库存管理设计")
    add_body_text(doc, "本项目采用三级库存模型（TOTAL / SOLD / RESERVED），确保库存数据的精确性和一致性。可用库存 = TOTAL - SOLD - RESERVED。")
    add_body_text(doc, "数据库层通过 CK_PRODUCT_QTY_BALANCE 约束保证 SOLD_QUANTITY + RESERVED_QUANTITY <= TOTAL_QUANTITY，服务层通过 InventorySnapshot 快照计算进行第一道防线校验。这种\u201c数据库约束 + 服务层双保险\u201d的设计模式，即使绕过应用层直接操作数据库，约束依然生效。")

    add_heading_3(doc, "4.4.6 议价功能设计")
    add_body_text(doc, "议价功能在聊天模块中实现，支持买卖双方通过议价卡片进行价格协商。议价状态流转：PENDING → ACCEPTED（生成订单）/ REJECTED / SUPERSEDED（被新报价替代）。")
    add_body_text(doc, "接受报价时的处理流程：验证报价状态 → 替换旧的待处理报价 → 创建议价订单 → 更新报价状态 → 通知对方。整个过程在事务内完成，确保数据一致性。")

    add_heading_3(doc, "4.4.7 SSE 实时推送设计")
    add_body_text(doc, "系统使用 SSE（Server-Sent Events）实现实时消息推送，主要应用于客服消息、订单状态变更、通知推送等场景。")
    add_body_text(doc, "SSE 连接管理使用 ConcurrentHashMap 维护用户与 SseEmitter 的映射关系，超时时间设置为 5 分钟。推送场景包括：客服回复、订单状态变更、新通知、议价响应。")

    add_heading_3(doc, "4.4.8 AI Agent 架构设计")
    add_body_text(doc, "本项目采用\u201c受控 Agent\u201d架构，AI 不直接访问数据库，而是通过应用层提供的上下文进行推理。处理流程：用户请求 → Controller → DeepSeekChatService（构建 Prompt，注入业务上下文和系统约束）→ DeepSeek API → 解析响应 → 验证 → 执行业务逻辑 → 返回结果。")
    add_body_text(doc, "安全控制机制包括：上下文隔离（Agent 只能访问应用层显式提供的数据）、输出验证（JSON Schema 验证）、审计日志（每次调用记录到 BUSINESS_AUDIT_LOG）、人工复核（关键决策需管理员确认）。")

    add_heading_3(doc, "4.4.9 设计模式应用")
    add_table(doc,
        ["设计模式", "应用场景", "实现方式"],
        [
            ["策略模式", "订单状态流转", "不同状态对应不同的处理策略"],
            ["工厂模式", "DTO 转换", "DtoFactory 统一创建 DTO 对象"],
            ["观察者模式", "SSE 消息推送", "SseEmitter 监听器模式"],
            ["模板方法模式", "审计日志记录", "抽象审计基类，子类实现具体逻辑"],
            ["责任链模式", "AI Agent 处理", "Prompt 构建 → 调用 → 验证 → 执行"],
            ["单例模式", "配置管理", "Spring Bean 默认单例"],
            ["建造者模式", "复杂对象构建", "QueryBuilder 构建复杂查询"],
        ],
        col_widths=[3, 4, 9]
    )

    # 4.5
    add_heading_2(doc, "4.5 前端详细设计")

    add_heading_3(doc, "4.5.1 组件层次结构")
    add_body_text(doc, "前端包含 11 个页面组件，150+ 个按钮/交互元素。组件采用大驼峰命名，页面组件以 Page 为后缀。通用组件存放在 components 目录，页面组件存放在 pages 目录。")

    add_heading_3(doc, "4.5.2 路由与权限设计")
    add_body_text(doc, "路由分为三级：PublicRoute（未登录可访问）、ProtectedRoute（需登录）、AdminRoute（需管理员权限）。通过 React Router v6 的嵌套路由实现，配合 JWT Token 验证实现权限控制。")

    add_heading_3(doc, "4.5.3 状态管理设计")
    add_bullet_list(doc, [
        "本地状态：使用 React useState / useReducer 管理组件内部状态",
        "全局状态：使用 React Context API 管理用户认证、通知计数等全局状态",
        "服务端状态：使用自定义 Hooks 封装 API 调用，配合 useEffect 实现数据同步",
        "实时状态：通过 SSE 客户端监听服务端推送，实时更新 UI",
    ])

    add_heading_3(doc, "4.5.4 API 封装设计")
    add_body_text(doc, "前端通过自定义 Hooks 封装 API 调用，统一处理请求头（JWT Token）、错误处理、加载状态等。API 服务层使用 fetch API 发送请求，支持 GET、POST、PUT、DELETE 等 HTTP 方法。")

    # 4.6
    add_heading_2(doc, "4.6 核心业务流程设计")

    add_heading_3(doc, "4.6.1 交易链路")
    add_body_text(doc, "用户完整交易链路：注册登录 → 浏览商品（首页列表、搜索、筛选、排序）→ 查看商品详情（图片、描述、卖家信息、评价）→ 直接下单/发起聊天议价 → 支付 → 等待卖家交付 → 确认完成 → 评价。")
    add_body_text(doc, "议价交易链路：发起聊天 → 发送消息 → 发送商品卡片 → 发送议价卡片 → 卖家接受报价 → 生成协商订单 → 支付 → 完成 → 评价。")

    add_heading_3(doc, "4.6.2 运营链路")
    add_body_text(doc, "管理员运营链路：管理员登录 → 仪表盘概览（关键指标）→ 商品审核（AI 审核建议 → 通过/驳回 → 通知卖家）→ 举报处理（AI 举报审核建议 → 处理/驳回 → 通知举报人）→ 用户管理 → 订单管理 → 客服会话 → 统计分析 → 分类维护 → 公告维护 → 数据库对象查看。")

    add_heading_3(doc, "4.6.3 AI 协同链路")
    add_body_text(doc, "AI Agent 协同链路：用户发布商品 → AI 发布助手润色（标题优化、文案优化、风险检测）→ 用户确认发布 → 进入待审核状态 → AI 审核助手分析（商品合规性、违规风险）→ 管理员审核（参考 AI 建议）→ 通过/驳回 → 用户收到通知 → 商品上架 → 买家浏览 → 发起客服咨询 → AI 客服自动回复 → 复杂问题转人工 → AI 客服草稿辅助 → 管理员发送回复 → SSE 实时推送给用户。")

    # 4.7
    add_heading_2(doc, "4.7 命名规范")

    add_heading_3(doc, "4.7.1 数据库命名规范")
    add_table(doc,
        ["对象类型", "命名规则", "示例"],
        [
            ["表名", "大写下划线分隔", "USER_INFO, PRODUCT, ORDERS"],
            ["主键", "PK_表名", "PK_USER_INFO"],
            ["外键", "FK_表名_引用表", "FK_PRODUCT_SELLER"],
            ["索引", "IDX_表名_字段", "IDX_PRODUCT_STATUS_TIME"],
            ["序列", "表名_SEQ", "USER_SEQ, PRODUCT_SEQ"],
            ["触发器", "TRG_表名_操作", "TRG_USER_INFO_INSERT"],
            ["存储过程", "小写下划线分隔", "user_total_trade"],
            ["函数", "fn_功能描述", "fn_product_available_qty"],
            ["约束", "CK_表名_字段", "CK_PRODUCT_PRICE"],
            ["唯一约束", "UK_表名_字段", "UK_USER_INFO_USERNAME"],
        ],
        col_widths=[3, 5, 8]
    )

    add_heading_3(doc, "4.7.2 Java 命名规范")
    add_table(doc,
        ["元素类型", "命名规则", "示例"],
        [
            ["类名", "大驼峰", "UserInfo, ProductService"],
            ["方法名", "小驼峰", "getUserById, createOrder"],
            ["常量", "大写下划线", "ORDER_PENDING, MAX_PAGE_SIZE"],
            ["变量", "小驼峰", "userId, orderStatus"],
            ["DTO 类", "业务名+Dtos 内部类", "OrderDtos.OrderView"],
        ],
        col_widths=[3, 5, 8]
    )

    add_heading_3(doc, "4.7.3 前端命名规范")
    add_table(doc,
        ["元素类型", "命名规则", "示例"],
        [
            ["组件名", "大驼峰+Page 后缀", "AuthPage, OrdersPage"],
            ["函数名", "小驼峰", "handleSubmit, fetchProducts"],
            ["状态变量", "小驼峰", "isLoading, productList"],
            ["CSS 类", "小写连字符", "product-card, order-status"],
        ],
        col_widths=[3, 5, 8]
    )

    # 4.8
    add_heading_2(doc, "4.8 数据库启动校验机制")
    add_body_text(doc, "本项目实现了 OracleSchemaValidator 组件，在 Spring Boot 启动时自动校验所有数据库对象是否存在。校验覆盖范围：")
    add_table(doc,
        ["校验类别", "校验对象数量", "说明"],
        [
            ["表和列", "17 张表 + 100+ 列", "确保所有业务表和字段存在"],
            ["索引", "29 个", "确保查询性能优化对象存在"],
            ["序列", "17 个", "确保主键生成机制正常"],
            ["触发器", "23 个", "确保 ID 自增和审计触发器正常"],
            ["约束", "25+ 个", "确保数据完整性约束存在"],
            ["视图", "1 个", "HOT_PRODUCTS 热门商品视图"],
            ["存储过程", "3 个", "业务逻辑下沉对象"],
            ["函数", "2 个", "工具函数"],
            ["物化视图", "1 个", "用户交易快照"],
            ["调度任务", "1 个", "定时刷新任务"],
            ["数据库用户", "4 个", "应用用户、运行时用户、只读用户、审计用户"],
            ["LOB 表空间", "1 个", "大对象存储表空间"],
        ],
        col_widths=[3, 3.5, 9.5]
    )

    # 4.9
    add_heading_2(doc, "4.9 模块主要功能与界面截图")
    add_body_text(doc, "本节展示系统各主要模块的实现界面截图，直观呈现系统的功能实现效果。")

    add_heading_3(doc, "4.9.1 首页界面")
    add_body_text(doc, "首页是用户进入系统后的第一个页面，展示商品列表、搜索框、分类筛选、排序选项等核心功能。用户可以通过关键词搜索商品，按分类筛选，按时间或价格排序。首页同时展示系统公告和热门商品推荐。")
    add_image_if_exists(doc, "screenshot-home.png", width=5.5, caption="图 4-1 首页界面截图")

    add_heading_3(doc, "4.9.2 商品发布页面")
    add_body_text(doc, "商品发布页面支持用户发布出售单（SALE）和求购单（WANTED）两种类型的商品。用户填写商品标题、描述、价格、库存、分类等信息，上传商品图片。系统集成 AI 发布助手，可自动润色商品标题和描述，建议合理价格和分类。")
    add_image_if_exists(doc, "screenshot-publish.png", width=5.5, caption="图 4-2 商品发布页面截图")

    add_heading_3(doc, "4.9.3 订单页面")
    add_body_text(doc, "订单页面展示用户的购买订单和出售订单列表，支持按订单状态（待支付、已支付、已完成、已取消）筛选。用户可以进行支付、取消、确认收货等操作。订单页面同时展示订单详情，包括商品信息、价格、数量、状态变更历史等。")
    add_image_if_exists(doc, "screenshot-orders.png", width=5.5, caption="图 4-3 订单页面截图")

    add_heading_3(doc, "4.9.4 客服会话页面")
    add_body_text(doc, "客服会话页面提供用户与平台客服的实时通讯功能。支持 AI 智能客服自动回复和人工客服介入两种模式。用户可以选择 AI 优先或仅人工客服模式。客服消息通过 SSE 实时推送到用户端，确保消息的即时性。")
    add_image_if_exists(doc, "screenshot-support.png", width=5.5, caption="图 4-4 客服会话页面截图")

    add_heading_3(doc, "4.9.5 管理后台界面")
    add_body_text(doc, "管理后台为管理员提供全面的平台运营管理能力，包括仪表盘概览、商品审核、举报处理、用户管理、订单管理、数据统计、分类管理、公告维护等功能模块。管理后台集成 AI 审核助手，为管理员提供商品审核建议。")
    add_image_if_exists(doc, "screenshot-admin.png", width=5.5, caption="图 4-5 管理后台界面截图")

    add_heading_3(doc, "4.9.6 数据库管理界面")
    add_body_text(doc, "数据库管理界面展示 Oracle 数据库的对象信息，包括表、序列、触发器、索引、视图、物化视图、存储过程、函数、调度任务等。管理员可以通过该界面查看数据库对象的状态和统计信息，便于数据库运维管理。")
    add_image_if_exists(doc, "screenshot-admin-database.png", width=5.5, caption="图 4-6 数据库管理界面截图")

    add_heading_3(doc, "4.9.7 界面功能对照表")
    add_body_text(doc, "各截图对应的功能模块和核心操作如下表所示：")
    add_table(doc,
        ["截图编号", "页面名称", "所属模块", "核心功能", "关键交互"],
        [
            ["图 4-1", "首页", "商品管理", "商品列表展示、搜索、筛选、排序", "关键词搜索、分类筛选、价格排序"],
            ["图 4-2", "商品发布", "商品管理", "商品信息发布、AI 润色", "表单填写、图片上传、AI 助手"],
            ["图 4-3", "订单页面", "订单管理", "订单列表、状态管理", "支付、取消、确认收货"],
            ["图 4-4", "客服会话", "客服会话", "实时客服通讯", "消息发送、AI/人工切换"],
            ["图 4-5", "管理后台", "管理后台", "平台运营管理", "商品审核、举报处理、数据统计"],
            ["图 4-6", "数据库管理", "管理后台", "数据库对象查看", "对象列表、统计信息"],
        ],
        col_widths=[2, 2.5, 2.5, 4, 5]
    )

    # 4.10
    add_heading_2(doc, "4.10 测试与验证")

    add_heading_3(doc, "4.10.1 测试概述")
    add_body_text(doc, "项目测试覆盖 13 个测试模块，共 87 个测试项，全部通过。测试模块包括：登录功能、首页功能、商品详情页、商品发布、订单流程、消息聊天、客服会话、个人信息、退出登录、多账号消息收发、多账号订单交易、多账号商品查看、议价功能交互。")

    add_heading_3(doc, "4.10.2 测试结果汇总")
    add_table(doc,
        ["测试模块", "测试项数", "通过数", "通过率"],
        [
            ["登录功能", "8", "8", "100%"],
            ["首页功能", "7", "7", "100%"],
            ["商品详情页", "6", "6", "100%"],
            ["商品发布", "7", "7", "100%"],
            ["订单流程", "8", "8", "100%"],
            ["消息聊天", "7", "7", "100%"],
            ["客服会话", "6", "6", "100%"],
            ["个人信息", "5", "5", "100%"],
            ["退出登录", "3", "3", "100%"],
            ["多账号消息收发", "7", "7", "100%"],
            ["多账号订单交易", "8", "8", "100%"],
            ["多账号商品查看", "7", "7", "100%"],
            ["议价功能交互", "8", "8", "100%"],
            ["合计", "87", "87", "100%"],
        ],
        col_widths=[4, 3, 3, 3]
    )

    add_heading_3(doc, "4.10.3 构建验证")
    add_body_text(doc, "后端构建验证：Maven 编译通过，Spring Boot 启动正常，数据库连接成功，所有校验对象存在。前端构建验证：Vite 构建通过，页面路由正常，API 调用正常，SSE 连接正常。")

    add_page_break(doc)


def create_chapter_5(doc):
    """第五章：心得体会"""
    add_heading_1(doc, "五、心得体会")

    # 5.1 杨想成
    add_heading_2(doc, "5.1 杨想成（学号：55230817）心得体会")
    add_body_text(doc, "这次项目开发我主要负责数据库设计、实时客服对话、Agent Desk 设计、商品出售与聊天通讯、举报审核与管理后台、安全认证体系、性能优化这些核心模块，大概占了整个项目一半的工作量。说实话，这个项目做下来真的挺有挑战的，但也让我学到了很多东西。")

    add_heading_3(doc, "5.1.1 Oracle 数据库深度应用")
    add_body_text(doc, "数据库设计这块是我从零开始搞的，包括表空间分层、表结构设计、序列生成、触发器编写、存储过程开发，还有物化视图创建。一开始觉得挺复杂的，但慢慢做下来就发现其实很有逻辑性。比如表空间分离，我把数据、索引和大对象分别放到不同的表空间里（CAMPUS_TRADE_DATA、CAMPUS_TRADE_IDX、CAMPUS_TRADE_LOB），这样不仅 I/O 性能更好，管理起来也方便多了。")
    add_body_text(doc, "权限设计这块我也花了不少心思。我搞了四个角色（CAMPUS_TRADE_APP_ROLE、RUNTIME_ROLE、READONLY_ROLE、AUDITOR），分别对应应用层、运行时、只读查询和审计，这样每个角色只能干自己该干的事，安全性大大提高。触发器编写真的是个技术活，为了实现商品审核日志和订单状态日志的自动记录，我写了好几个审计触发器。刚开始老是出错，后来慢慢摸索，终于掌握了 :OLD 和 :NEW 伪记录的用法，还有条件触发的技巧。存储过程 user_total_trade 把用户交易统计逻辑放到数据库层，减少了应用层的计算负担，这个设计我觉得还是挺巧妙的。")

    add_heading_3(doc, "5.1.2 实时客服对话与 SSE 技术")
    add_body_text(doc, "实时客服对话是我做的另一个核心功能。我选了 SSE（Server-Sent Events）来做实时推送，主要是因为它实现简单，而且支持自动重连，特别适合客服消息推送这种场景。我用 ConcurrentHashMap 管理 SSE 连接池，设置了 5 分钟超时，连接不用了就自动清理，避免资源浪费。")
    add_body_text(doc, "用户间对话这块，我用了会话加消息的双表结构，支持多对多聊天。议价功能我觉得挺有意思的，把报价卡片嵌入到聊天消息里，买家可以报价，卖家可以接受、拒绝或者还价，整个流程用状态机管理，保证状态不会乱。做这个功能的时候我深刻体会到，好的用户体验背后都是严谨的逻辑设计在支撑。")

    add_heading_3(doc, "5.1.3 Agent Desk 与受控 Agent 架构")
    add_body_text(doc, "Agent Desk 是我觉得这个项目里最有创新性的部分。我提出了"Controlled Agent + Route"的架构理念，简单说就是不让 AI 直接操作数据库或者修改业务状态，而是把 AI 的能力限定在受控范围内。每个 Agent（发布助手、审核助手、客服助手、举报审核助手）都有明确的职责边界，不能越界。")
    add_body_text(doc, "Agent 通过 Route 机制跟业务系统交互，所有的 AI 请求都要经过统一的路由层，做上下文隔离、权限校验和审计日志记录。这样设计的好处是，就算 AI 输出异常内容，也不会对业务数据造成破坏。我还给每个 Agent 设计了结构化的 Prompt 模板，把用户信息、商品详情、历史对话这些上下文信息注入进去，AI 回复的准确性确实提高了不少。这次实践让我明白，AI 不是万能的，关键是怎么用好它。")

    add_heading_3(doc, "5.1.4 安全认证体系与性能优化")
    add_body_text(doc, "安全认证这块我集成了 Spring Security 和 JWT，实现了无状态的 Token 认证。用户登录后生成 JWT Token，后面的请求都通过 Token 来验证身份，不用在服务端存 Session，省了不少资源。我还搞了 Token 刷新机制，Token 快过期前用户可以无感刷新，体验好了很多。")
    add_body_text(doc, "性能优化是开发后期我重点关注的方向。数据库层面，我给高频查询字段建了索引（比如 IDX_PRODUCT_STATUS_TIME、IDX_ORDERS_BUYER_STATUS），慢查询性能提升很明显。应用层用 Spring 的本地缓存缓存了分类列表、系统公告这些不怎么变的数据。并发控制这块我采用了"数据库约束 + 服务层双保险"的设计，服务层先校验库存，数据库层再用 CHECK 约束兜底，关键操作用 SELECT FOR UPDATE 行级锁防止超卖。这个设计虽然复杂了点，但确实有效。")

    add_heading_3(doc, "5.1.5 总结与展望")
    add_body_text(doc, "总的来说，这个项目让我深刻体会到了全栈开发的复杂性和挑战性。从数据库设计到后端开发，从前端集成到 AI 应用，每个环节都得严谨设计、细致实现。特别是在 Oracle 企业级特性的应用上，我从最开始只会建表，到后来能写存储过程、触发器、物化视图，还能做权限分层，技术水平确实提升了不少。未来我还想继续优化系统架构，引入 Redis 分布式缓存、消息队列这些技术，让系统性能和可靠性再上一个台阶。")

    # 5.2 叶子扬
    add_heading_2(doc, "5.2 叶子扬（学号：55230829）心得体会")
    add_body_text(doc, "我在这个项目里主要负责商品求购与 PRODUCT 共用表单的解耦设计、发布与订单交互流程的后端总 API、订单状态机与三级库存模型、CSV 导入导出功能、AgentMemory 持久化与卖家画像 Prompt 设计，还有对应模块的测试，大概占了 30% 的工作量。做这些功能的过程中，我在业务逻辑建模和数据持久化方面真的学到了不少。")

    add_heading_3(doc, "5.2.1 商品求购与发布表单的解耦设计")
    add_body_text(doc, "商品求购功能是平台的一个重要补充，用户可以发布求购信息，等卖家主动联系。设计的时候我纠结了很久：是单独搞一套表和表单，还是跟现有的商品发布共用数据结构？后来分析了一下，决定采用"类型字段区分 + 共用表单"的方案，在 PRODUCT 表里加了个 LISTING_TYPE 字段（SELL/WANTED），用这个字段来区分出售商品和求购信息。")
    add_body_text(doc, "这个方案的好处是大部分商品管理逻辑都能复用，代码冗余少了很多。但问题也跟着来了，表单验证和前端展示变得复杂了。为了解决这个问题，我在后端设计了动态验证规则，根据 LISTING_TYPE 动态调整必填字段和校验逻辑；前端则通过条件渲染，根据类型展示不同的表单字段。这次设计让我深刻理解了"复用与解耦"之间的平衡，真的是一门艺术。")

    add_heading_3(doc, "5.2.2 订单状态机与三级库存模型")
    add_body_text(doc, "订单状态机是我觉得这个项目里最有挑战性的设计之一。订单从创建到完成，要经历"待支付 → 已支付 → 已完成"或者"待支付 → 已取消"的状态流转。为了保证状态流转不出错，我设计了严格的状态机模型，定义了合法的状态转换路径，在服务层做了状态校验。任何非法的状态转换都会被拒绝，还会返回明确的错误信息。")
    add_body_text(doc, "三级库存模型（TOTAL_QUANTITY / SOLD_QUANTITY / RESERVED_QUANTITY）是另一个核心设计。TOTAL_QUANTITY 是商品总库存，SOLD_QUANTITY 是已成交数量，RESERVED_QUANTITY 是已锁定数量（待支付订单占用）。用户下单时 RESERVED_QUANTITY 增加，支付成功后 RESERVED_QUANTITY 减少、SOLD_QUANTITY 增加，订单取消时 RESERVED_QUANTITY 减少。这个设计既保证了库存数据准确，又支持了订单超时自动释放库存。")
    add_body_text(doc, "为了防止库存超卖，我搞了"数据库约束 + 服务层双保险"的设计。在 Oracle 数据库里加了 CK_PRODUCT_QTY_BALANCE 约束（TOTAL_QUANTITY = SOLD_QUANTITY + RESERVED_QUANTITY + 可用数量），确保数据在任何情况下都不会不一致。服务层则通过 InventorySnapshot 快照计算，在下单前进行库存校验。双重保障，心里踏实多了。")

    add_heading_3(doc, "5.2.3 CSV 导入导出功能")
    add_body_text(doc, "CSV 导入导出功能主要是给管理员用的，方便他们批量管理数据。我用了 Apache Commons CSV 库来实现用户、商品、订单、举报、分类等核心业务数据的导入导出。导出功能相对简单，把数据库查询结果转成 CSV 格式，通过 HTTP 响应流返回给客户端就行，支持大数据量的流式导出，不会内存溢出。")
    add_body_text(doc, "导入功能就复杂多了，得处理数据校验、重复检测、事务回滚这些问题。我设计了"预校验 → 正式导入 → 结果反馈"的三阶段流程：先对上传的 CSV 文件做格式校验和数据预校验，把所有错误行检测出来返回给用户；用户修正后再上传，系统在事务内执行正式导入，任何一行数据校验失败都会触发整体回滚，保证数据一致性。这个流程虽然复杂，但用起来确实靠谱。")

    add_heading_3(doc, "5.2.4 AgentMemory 持久化与卖家画像 Prompt 设计")
    add_body_text(doc, "AgentMemory 持久化是 AI Agent 架构的重要组成部分。为了让 AI 助手能记住历史对话和上下文，我设计了 AgentMemory 的数据库持久化方案，把 Agent 的会话历史、用户画像、上下文信息都存到数据库里，这样 Agent 重启后还能恢复记忆，不会"失忆"。")
    add_body_text(doc, "卖家画像 Prompt 设计是为了提升 AI 助手对卖家信誉评估的准确性。我分析了卖家的历史交易数据（成交数量、评价评分、举报记录、响应时间等），构建了多维度的卖家画像，然后把这些画像信息注入到 AI 的 Prompt 里。AI 根据卖家画像生成的审核建议和客服回复确实更精准了。这次实践让我深刻理解了 Prompt 工程的重要性：好的 Prompt 不只是文字描述，更是结构化的数据注入和上下文管理。")

    add_heading_3(doc, "5.2.5 总结与展望")
    add_body_text(doc, "通过这个项目，我在业务逻辑建模、数据持久化、并发控制等方面真的收获很大。特别是订单状态机和三级库存模型的设计，让我理解了复杂业务场景下怎么保障数据一致性。CSV 导入导出功能也提升了我的数据处理能力。未来我还想进一步学习分布式事务、消息队列这些技术，为系统的高可用性和可扩展性提供更好的支持。")

    # 5.3 王骁
    add_heading_2(doc, "5.3 王骁（学号：55230825）心得体会")
    add_body_text(doc, "我在这个项目里主要负责系统公告和通知的设计、发布与订单交互流程的前端设计，还有对应模块的测试，大概占了 10% 的工作量。虽然工作量相对少一些，但每个模块都让我受益匪浅，特别是在前端开发和用户体验设计方面学到了很多实用的东西。")

    add_heading_3(doc, "5.3.1 系统公告与通知模块设计")
    add_body_text(doc, "系统公告是平台向用户传达重要信息的重要渠道。我设计了系统公告的数据库表结构（SYSTEM_NOTICE），支持公告标题、内容（CLOB 类型）、发布状态、发布时间、失效时间等字段。公告内容用 Oracle CLOB 类型存储，长文本也没问题。后端我实现了公告的 CRUD 接口，还有按状态筛选、按时间排序的查询功能。")
    add_body_text(doc, "用户通知模块就更复杂了，得支持多种通知类型（系统通知、订单通知、聊天通知、举报通知等）。我设计了 USER_NOTIFICATION 表，记录通知类型、目标用户、关联业务 ID、已读状态等字段。通过 UserNotificationService，我实现了通知的创建、查询、标记已读、批量删除等功能。用户体验上，我在前端做了通知角标，用户有未读通知时导航栏会显示未读数量，点开后展开通知列表，这个设计用户反馈还不错。")

    add_heading_3(doc, "5.3.2 发布与订单交互流程的前端设计")
    add_body_text(doc, "商品发布页面是用户与平台交互的重要入口。我用 React 组件化开发，把发布表单拆成了多个子组件（基本信息、商品描述、图片上传、价格设置等），每个子组件独立管理自己的状态和验证逻辑。通过 React Hook Form，我实现了表单的统一验证和错误提示。图片上传功能支持多图选择和预览，用户提交前可以查看和删除已选图片，用起来挺方便的。")
    add_body_text(doc, "订单交互流程的前端设计我更加注重用户体验。我设计了订单列表页面，支持按订单状态（待支付、已支付、已完成、已取消）筛选，还能按时间排序。订单详情页面展示了完整的订单信息，包括商品详情、价格、数量、状态变更历史等。对于待支付订单，我做了倒计时功能，提示用户订单剩余支付时间，超时后自动刷新页面状态。这些细节设计确实提升了用户的操作体验，减少了困惑和误操作。")

    add_heading_3(doc, "5.3.3 前端组件化与状态管理")
    add_body_text(doc, "在这个项目里，我深入实践了 React 组件化开发理念。把通用功能（比如产品卡片、操作弹窗、聊天线程、图片展示等）封装成可复用组件，代码冗余少了很多，开发效率也提高了。每个组件都有清晰的 Props 接口和内部状态管理，保证了组件的独立性和可测试性。")
    add_body_text(doc, "状态管理这块，我用 React Context API 管理全局状态（比如用户认证信息、通知状态等），避免了 Props Drilling 问题。局部状态就用 useState 和 useReducer 管理。通过这次实践，我理解了不同状态管理方案的适用场景：简单的全局状态用 Context API 就够了，复杂的业务状态可能就得引入 Redux 或 Zustand 这些专业的状态管理库了。")

    add_heading_3(doc, "5.3.4 总结与展望")
    add_body_text(doc, "通过这个项目，我在前端开发、用户体验设计、组件化架构等方面确实进步了不少。特别是系统公告和通知模块的设计，让我理解了后端数据结构与前端展示之间的映射关系。发布和订单流程的前端设计也提升了我的交互设计能力。未来我还想进一步学习前端性能优化、无障碍访问（Accessibility）、响应式设计这些技术，争取给用户带来更好的使用体验。")

    # 5.4 傅灵波
    add_heading_2(doc, "5.4 傅灵波（学号：55230809）心得体会")
    add_body_text(doc, "我在这个项目里主要负责需求分析（选题背景调研）、报告撰写与梳理，还有对应模块的测试，大概占了 10% 的工作量。虽然我的工作重点不在代码开发，但通过深入参与需求分析和报告撰写，我对软件工程的完整流程有了更全面的认识，特别是在需求调研、文档撰写和项目管理方面积累了不少经验。")

    add_heading_3(doc, "5.4.1 需求分析与选题背景调研")
    add_body_text(doc, "需求分析真的是软件开发的起点，也是决定项目成败的关键环节。在选题背景调研阶段，我通过问卷调查、用户访谈、竞品分析等方式，深入了解了校园二手交易市场的现状和痛点。调研发现，校园学生群体在教材、数码设备、生活用品等品类上确实存在大量闲置资源流转需求，但现有渠道（微信群、QQ群、贴吧等）问题挺多的：信息碎片化严重、缺乏审核机制、交易保障不足、信用体系缺失。")
    add_body_text(doc, "基于调研结果，我撰写了详细的需求分析文档，明确了系统的核心功能模块（用户管理、商品管理、订单管理、评价系统、举报系统、管理后台等）和非功能需求（性能、安全性、可用性、可扩展性等）。在需求分析过程中，我学习了怎么用用例图、活动图、状态图等 UML 工具进行需求建模，怎么把模糊的用户需求转化为清晰的功能规格说明。这次实践让我深刻理解了"需求是软件工程的基石"这句话的含义，需求没做好，后面开发再努力也是白搭。")

    add_heading_3(doc, "5.4.2 报告撰写与文档梳理")
    add_body_text(doc, "报告撰写是我在这个项目里的另一项核心工作。我负责把整个项目的设计思路、技术选型、实现细节、测试结果等内容整理成结构化的开发报告。撰写过程中最大的挑战是怎么把复杂的技术内容以清晰、准确、易懂的方式呈现出来，这个真的不容易。")
    add_body_text(doc, "为了解决这个问题，我采用了"总-分-总"的报告结构：先在概述部分介绍项目背景、目标、技术选型和开发周期，让读者对项目有个整体认识；然后在需求说明、总体设计、详细设计等章节里，按模块逐一展开，深入讲解每个功能的设计思路和实现细节；最后在心得体会和附录部分，总结项目经验，提供技术参考。在文档撰写过程中，我学习了怎么用表格、图表、代码块等元素增强文档的可读性，怎么保持文档风格的一致性，怎么进行版本管理和内容校对。这些技能以后肯定用得上。")

    add_heading_3(doc, "5.4.3 测试与质量保障")
    add_body_text(doc, "虽然我的主要工作不是代码开发，但我深度参与了项目的测试工作。我负责设计了测试用例，覆盖了登录功能、首页功能、商品详情页、商品发布、订单流程、消息聊天、客服会话、个人信息、退出登录、多账号消息收发、多账号订单交易、多账号商品查看、议价功能交互等 13 个测试模块，总共 87 个测试项。")
    add_body_text(doc, "在测试过程中，我学习了功能测试、集成测试、多账号交互测试等方法。通过模拟真实用户的使用场景，我发现了多个潜在问题（比如库存并发控制、议价状态一致性、SSE 连接管理等），并及时反馈给开发团队进行修复。这次测试实践让我理解了质量保障在软件开发中的重要性：再好的设计也得经过严格的测试验证，才能确保系统的稳定性和可靠性。测试不是找茬，而是帮项目变得更好。")

    add_heading_3(doc, "5.4.4 总结与展望")
    add_body_text(doc, "通过参与这个项目，我在需求分析、文档撰写、测试验证等方面确实获得了全面的提升。我深刻认识到，软件工程真的不只是写代码，更是一个系统工程，需要需求分析、架构设计、开发实现、测试验证、文档撰写等多个环节的协同配合。每个环节都至关重要，任何一个环节疏忽了都可能导致项目失败。未来我还想进一步学习项目管理、敏捷开发、DevOps 这些知识，提升自己的综合能力，为参与更大型的软件项目做好准备。这次项目经历对我来说真的很宝贵。")

    add_page_break(doc)


def create_appendix(doc):
    """附录"""
    add_heading_1(doc, "附录")

    # A
    add_heading_2(doc, "A. 数据库对象统计总览")
    add_table(doc,
        ["类别", "数量", "关键对象"],
        [
            ["表空间", "3", "CAMPUS_TRADE_DATA, CAMPUS_TRADE_IDX, CAMPUS_TRADE_LOB"],
            ["数据库用户", "4", "CAMPUS_TRADE_APP, RUNTIME, READONLY, AUDITOR"],
            ["数据库角色", "3", "CAMPUS_TRADE_APP_ROLE, RUNTIME_ROLE, READONLY_ROLE"],
            ["业务表", "17", "USER_INFO, PRODUCT, ORDERS, CHAT_MESSAGE 等"],
            ["序列", "17", "USER_SEQ, PRODUCT_SEQ, ORDER_SEQ 等"],
            ["触发器", "23", "TRG_USER_INFO_INSERT, TRG_PRODUCT_AUDIT 等"],
            ["索引", "29", "IDX_PRODUCT_STATUS_TIME, IDX_ORDERS_BUYER_STATUS 等"],
            ["视图", "1", "HOT_PRODUCTS"],
            ["物化视图", "1", "MV_USER_TRADE_SNAPSHOT"],
            ["存储过程", "3", "user_total_trade, write_business_audit_log, refresh_user_trade_snapshot"],
            ["函数", "2", "fn_audit_escape, fn_product_available_qty"],
            ["调度任务", "1", "JOB_REFRESH_TRADE_SNAPSHOT"],
            ["约束", "25+", "PK/FK/CK/UQ 约束，覆盖数据完整性校验"],
            ["大对象", "2", "PRODUCT.PRODUCT_IMAGE (BLOB), SYSTEM_NOTICE.CONTENT (CLOB)"],
        ],
        col_widths=[3, 1.5, 11.5]
    )

    # B
    add_heading_2(doc, "B. 技术栈版本清单")
    add_table(doc,
        ["技术", "版本", "用途"],
        [
            ["React", "19.2.4", "前端框架"],
            ["Vite", "8.0.0", "前端构建工具"],
            ["React Router DOM", "6.28.1", "前端路由"],
            ["Spring Boot", "3.3.4", "后端框架"],
            ["Spring Security", "6.x", "安全框架"],
            ["Spring Data JPA", "3.x", "数据访问"],
            ["Hibernate", "6.x", "ORM 框架"],
            ["HikariCP", "5.x", "连接池"],
            ["JWT (jjwt)", "0.12.x", "Token 认证"],
            ["Oracle JDBC", "21.x (ojdbc8)", "数据库驱动"],
            ["Oracle Database", "11g", "关系型数据库"],
            ["DeepSeek API", "v1", "AI 集成"],
            ["Maven", "3.9.x", "项目构建"],
            ["JDK", "17+", "Java 运行环境"],
            ["Node.js", "18+", "前端运行环境"],
        ],
        col_widths=[4, 3, 9]
    )

    # C
    add_heading_2(doc, "C. 核心 API 接口清单")
    add_table(doc,
        ["模块", "接口路径", "方法", "说明"],
        [
            ["认证", "/api/auth/register", "POST", "用户注册"],
            ["认证", "/api/auth/login", "POST", "用户登录"],
            ["认证", "/api/auth/profile", "GET", "获取用户信息"],
            ["商品", "/api/products", "GET", "商品列表"],
            ["商品", "/api/products/{id}", "GET", "商品详情"],
            ["商品", "/api/products", "POST", "发布商品"],
            ["商品", "/api/products/{id}", "PUT", "更新商品"],
            ["订单", "/api/orders", "GET", "我的订单"],
            ["订单", "/api/orders", "POST", "创建订单"],
            ["订单", "/api/orders/{id}/pay", "POST", "支付订单"],
            ["订单", "/api/orders/{id}/cancel", "POST", "取消订单"],
            ["订单", "/api/orders/{id}/complete", "POST", "完成订单"],
            ["聊天", "/api/chat/conversations", "GET", "会话列表"],
            ["聊天", "/api/chat/messages", "POST", "发送消息"],
            ["聊天", "/api/chat/offers/{id}/accept", "POST", "接受报价"],
            ["客服", "/api/support/connect", "GET", "SSE 连接"],
            ["客服", "/api/support/messages", "POST", "发送客服消息"],
            ["评价", "/api/reviews", "POST", "提交评价"],
            ["举报", "/api/reports", "POST", "提交举报"],
            ["管理", "/api/admin/users", "GET", "用户列表"],
            ["管理", "/api/admin/products/pending", "GET", "待审核商品"],
            ["管理", "/api/admin/products/{id}/approve", "POST", "审核通过"],
            ["管理", "/api/admin/reports", "GET", "举报列表"],
            ["管理", "/api/admin/stats", "GET", "统计数据"],
            ["AI", "/api/ai/publish-assistant", "POST", "发布助手"],
            ["AI", "/api/ai/support-assistant", "POST", "客服助手"],
            ["AI", "/api/ai/audit-assistant", "POST", "审核助手"],
        ],
        col_widths=[2, 5.5, 2, 6.5]
    )

    # D
    add_heading_2(doc, "D. 项目文件结构")
    add_code_block(doc, """
campus-trade/
├── frontend/                    # 前端项目
│   ├── src/
│   │   ├── components/          # 通用组件
│   │   ├── pages/               # 页面组件
│   │   ├── hooks/               # 自定义 Hooks
│   │   ├── services/            # API 服务
│   │   ├── context/             # React Context
│   │   ├── App.jsx              # 路由配置
│   │   └── main.jsx             # 入口文件
│   ├── package.json
│   └── vite.config.js
├── backend/                     # 后端项目
│   ├── src/main/java/com/campus/trade/
│   │   ├── config/              # 配置类
│   │   ├── controller/          # 控制器
│   │   ├── service/             # 服务层
│   │   ├── repository/          # 数据访问
│   │   ├── model/               # 实体类
│   │   ├── dto/                 # 数据传输对象
│   │   ├── security/            # 安全组件
│   │   ├── exception/           # 异常处理
│   │   └── scheduler/           # 定时任务
│   ├── src/main/resources/
│   │   ├── application.yml      # 配置文件
│   │   └── data.sql             # 初始数据
│   └── pom.xml                  # Maven 配置
├── sql/                         # 数据库脚本
│   ├── create_user_and_tablespace.sql
│   └── oracle11g_schema.sql
├── screenshots/                 # 截图目录
└── 项目报告.md                  # 项目报告""")


# ============================================================
# 主函数
# ============================================================

def main():
    doc = Document()

    # 设置默认字体
    style = doc.styles['Normal']
    font = style.font
    font.name = FONT_BODY
    font.size = Pt(10.5)
    style.element.rPr.rFonts.set(qn('w:eastAsia'), FONT_BODY)

    # 设置页面边距
    for section in doc.sections:
        section.top_margin = Cm(2.54)
        section.bottom_margin = Cm(2.54)
        section.left_margin = Cm(3.17)
        section.right_margin = Cm(3.17)

    # 生成各章节
    print("正在生成封面...")
    create_cover_page(doc)

    print("正在生成目录...")
    create_toc_page(doc)

    print("正在生成第一章...")
    create_chapter_1(doc)

    print("正在生成第二章...")
    create_chapter_2(doc)

    print("正在生成第三章...")
    create_chapter_3(doc)

    print("正在生成第四章...")
    create_chapter_4(doc)

    print("正在生成第五章...")
    create_chapter_5(doc)

    print("正在生成附录...")
    create_appendix(doc)

    # 保存文件
    output_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), OUTPUT_FILE)
    doc.save(output_path)
    print(f"\n报告已成功生成：{output_path}")
    print(f"文件大小：{os.path.getsize(output_path) / 1024:.1f} KB")


if __name__ == "__main__":
    main()
