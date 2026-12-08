import { useState, useEffect, ChangeEvent } from 'react';
import { useNavigate, NavigateFunction } from 'react-router-dom';
import { api } from '../api';
import { useAuth } from '../auth';

export function AskPage() {
    useAuth();
    const navigate: NavigateFunction = useNavigate();

    const [title, setTitle] = useState('');
    const [body, setBody] = useState('');
    const [tags, setTags] = useState('');
    const [courseId, setCourseId] = useState<string>('');
    const [error, setError] = useState('');


    // 课程下拉列表
    const [courseList, setCourseList] = useState<{ id: number; name: string }[]>([]);

    useEffect(() => {
        // 课程下拉只是可选项：后端 /v1/courses 直接返回数组（不是 {items:[]}），
        // 任何异常都不能影响提问表单本身，否则整页会因渲染期异常白屏。
        const loadCourses = async () => {
            try {
                const res: Response = await fetch("/api/v1/courses", { credentials: "include" });
                if (!res.ok) return;
                const json: any = await res.json();
                const list = Array.isArray(json) ? json : json?.items;
                if (Array.isArray(list)) setCourseList(list);
            } catch {
                /* 忽略：没有课程时下拉保持为空 */
            }
        };
        loadCourses();
    }, []);

    const submit = async (): Promise<void> => {
        // 先做本地预校验：后端只返回笼统的 400，字段级原因在 errors[] 里前端没展示，
        // 这里直接给明确提示，避免"填完了却不知道哪一项不合法"。
        const cleanTitle = title.trim();
        const cleanBody = body.trim();
        const tagList = tags
            .split(/[，,\s]+/)
            .map((t) => t.trim().toLowerCase())
            .filter(Boolean);
        if (!cleanTitle) { setError('请填写标题'); return; }
        if (!cleanBody) { setError('请填写正文'); return; }
        if (tagList.length < 1 || tagList.length > 5) { setError('标签需要 1–5 个，用空格或逗号分隔'); return; }
        if (new Set(tagList).size !== tagList.length) { setError('标签不能重复'); return; }
        setError('');
        try {
            const payloadCourseId = courseId ? Number(courseId) : undefined;
            const { id } = await api.ask({
                courseId: payloadCourseId,
                title: cleanTitle,
                body: cleanBody,
                tags: tagList,
            });
            navigate(`/questions/${id}`);
        } catch (e) {
            setError((e as Error).message);
        }
    };

    return (
        <div className="form-page">
            <h1>提出一个问题</h1>

            <label>标题 (10‑150 字，尽量具体)
                <input value={title} onChange={(e: ChangeEvent<HTMLInputElement>) => setTitle(e.target.value)} />
            </label>

            <label>正文 (Markdown，至少 20 字，说明你尝试过什么、卡在哪里)
                <textarea rows={12} value={body} onChange={(e: ChangeEvent<HTMLTextAreaElement>) => setBody(e.target.value)} />
            </label>

            <label>标签 (1‑5 个，用空格或逗号分隔)
                <input value={tags} onChange={(e: ChangeEvent<HTMLInputElement>) => setTags(e.target.value)} />
            </label>

            <label>所属课程（可选）
                <select value={courseId} onChange={(e: ChangeEvent<HTMLSelectElement>) => setCourseId(e.target.value)}>
                    <option value="">不关联课程</option>
                    {courseList.map((c) => (
                        <option key={c.id} value={c.id}>{c.name}</option>
                    ))}
                </select>
            </label>

            {error && <p className="error">{error}</p>}
            <button className="primary" onClick={submit}>发布问题</button>
        </div>
    );
}
