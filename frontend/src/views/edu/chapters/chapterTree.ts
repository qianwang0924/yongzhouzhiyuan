import type { ChapterNode } from '@/api/edu/chapters'

export interface ChapterTreeNode extends ChapterNode { label: string; children: ChapterTreeNode[] }

export function composeChapterTree(items: ChapterNode[]) {
  const ordered = [...items].sort((first, second) => first.sortOrder - second.sortOrder || first.id - second.id)
  const nodes = new Map(ordered.map(row => [row.id, { ...row, label: row.title, children: [] } as ChapterTreeNode]))
  const roots: ChapterTreeNode[] = []
  for (const row of nodes.values()) {
    const parent = row.parentId ? nodes.get(row.parentId) : undefined
    if (parent) parent.children.push(row)
    else roots.push(row)
  }
  return roots
}
