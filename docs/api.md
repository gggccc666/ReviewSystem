
# ReviewSystem REST API

服务启动后默认地址为 http://127.0.0.1:8080，以下路径均有 /api 前缀。写请求带 X-Review-Request: 1，有正文时用 application/json。登录返回 HttpOnly 会话 Cookie，后续请求携带 Cookie。账号和试卷所有者取自会话。

| 方法和路径 | 请求 | 成功 |
|---|---|---|
| POST /accounts | username、password | 201，用户名 |
| POST /session | username、password | 200，用户名及 Set-Cookie |
| DELETE /session | 无 | 204 |
| GET /me | 无 | 200，用户名和按薄弱值降序排列的知识点 |
| GET /knowledge-points | subject 必填，chapter 可选 | 200，知识点列表 |
| GET /knowledge-points/{id} | 无 | 200，知识点 |
| GET /questions | 无 | 200，共享题库，包含停用题 |
| GET /questions/{id} | 无 | 200，题目 |
| POST /questions | 题目对象 | 201，题目 |
| PUT /questions/{id} | 完整题目对象，id 和路径一致 | 200，题目 |
| DELETE /questions/{id} | 无 | 204，逻辑删除 |
| GET /practice-settings | 无 | 200，个人练习设置 |
| PUT /practice-settings | choice、fillBlank、subjective、reviewPercent、subjects、rotate | 204 |
| POST /paper-previews | {} 使用练习设置，或提交 type 和 count | 200，previewToken、科目、各题型请求量和实际量 |
| DELETE /paper-previews/{token} | 无 | 204 |
| POST /papers | previewToken | 201，试卷与卷内题号 |
| GET /papers/{id} | 无 | 200，试卷 |
| GET /papers/{id}/exports/{file} | file 为 paper.txt、answer.txt 或 submission.txt | 200，UTF-8 文本附件 |
| POST /papers/{id}/grading-preview | answers，键为卷内题号 | 200，客观题分数及所有题的答案解析 |
| POST /papers/{id}/result | answers、selfScores | 200，正式成绩。重复提交返回已有成绩 |
| GET /papers/{id}/result | 无 | 200，正式成绩、解析和知识点得分 |
| GET /legacy/papers/{id} | 无 | 200，旧版未归属试卷 |
| GET /legacy/papers/{id}/result | 无 | 200，旧版未归属成绩 |

题目对象包含 id、knowledgePointId、type、stem、answer、explanation、directKnowledge、defaultScore 和 options。题型是 CHOICE、FILL_BLANK、SUBJECTIVE_ITEM。选择题需至少两个以大写字母为键的选项，答案对应一个选项。题库编辑后，之前生成的试卷沿用原快照。

练习设置示例：

```json
{"choice": 2, "fillBlank": 2, "subjective": 1, "reviewPercent": 50, "subjects": ["数据结构"], "rotate": false}
```

软件自带题库没有选择题。选用全科默认题量可能得到较少题目，以预览的 actualCount 为准。每个会话保存一份待确认预览，新预览会替换上一份。

评分示例。若 1 号题为主观题，则自评必须包含该题并在原卷满分以内。未答题仍保留题号，值用空字符串。纯客观卷使用空自评对象。

```json
{"answers": {"1": "我的答案", "2": ""}, "selfScores": {"1": 2}}
```

错误以 Problem Detail 表达，包含 status、title、detail 等字段。400 表示输入无效，401 表示没有有效登录，403 表示未携带写请求头，404 表示当前账户无法查询到资源，409 表示预览冲突或数据约束冲突，503 表示数据库操作失败。旧卷归档允许登录用户读取，没有写接口。
