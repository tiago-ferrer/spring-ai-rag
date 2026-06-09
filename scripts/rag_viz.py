from sentence_transformers import SentenceTransformer
from sklearn.metrics.pairwise import cosine_similarity
from sklearn.decomposition import PCA
import matplotlib.pyplot as plt
import matplotlib.patches as mpatches
import numpy as np

model = SentenceTransformer("all-MiniLM-L6-v2")

chunks = [
    "Java é a melhor linguagem de programação",
    "A turma ADJT se forma no segundo semestre de 2026",
    "Alunos da ADJT precisam fazer uma prova presencial agendada",
    "Da fase 1 a 4 da ADJT existe um Tech Challenge que tem nota total de 90",
    "A fase 5 o Hackathon vale 90 pontos",
    "A nota final de cada fase é a soma da nota do tech challenge ou hackathon com 10 pontos prova presencial"
]

pergunta = "Se eu tirei 80 na fase 4 e 10 na presencial, qual a minha nota final?"

vetores_chunks = model.encode(chunks)
vetor_pergunta = model.encode([pergunta])

similaridades = cosine_similarity(vetor_pergunta, vetores_chunks)[0]
top2_indices = similaridades.argsort()[::-1][:2]

# Reduz tudo para 2D com PCA
todos_vetores = np.vstack([vetores_chunks, vetor_pergunta])
pca = PCA(n_components=2)
vetores_2d = pca.fit_transform(todos_vetores)

chunks_2d = vetores_2d[:len(chunks)]
pergunta_2d = vetores_2d[len(chunks):]

# Plot
fig, ax = plt.subplots(figsize=(11, 7))
ax.set_facecolor("#0f1117")
fig.patch.set_facecolor("#0f1117")

for spine in ax.spines.values():
    spine.set_edgecolor("#444")
ax.tick_params(colors="#888")
ax.xaxis.label.set_color("#888")
ax.yaxis.label.set_color("#888")

# Desenha linhas de similaridade para os top-2 chunks
for idx in top2_indices:
    ax.plot(
        [pergunta_2d[0, 0], chunks_2d[idx, 0]],
        [pergunta_2d[0, 1], chunks_2d[idx, 1]],
        color="#f0a500", linewidth=1.2, linestyle="--", alpha=0.6, zorder=1
    )
    mid_x = (pergunta_2d[0, 0] + chunks_2d[idx, 0]) / 2
    mid_y = (pergunta_2d[0, 1] + chunks_2d[idx, 1]) / 2
    ax.text(mid_x, mid_y, f"sim={similaridades[idx]:.2f}",
            color="#f0a500", fontsize=8, ha="center", alpha=0.85)

# Plota os chunks
for i, (x, y) in enumerate(chunks_2d):
    is_top2 = i in top2_indices
    color = "#00c896" if is_top2 else "#4a90d9"
    size = 180 if is_top2 else 120
    ax.scatter(x, y, color=color, s=size, zorder=3, edgecolors="white", linewidths=0.5)

    label = chunks[i]
    if len(label) > 42:
        label = label[:42] + "…"
    ax.annotate(
        f"[{i}] {label}",
        (x, y), textcoords="offset points", xytext=(10, 6),
        fontsize=8.5, color="#cdd6f4",
        bbox=dict(boxstyle="round,pad=0.3", fc="#1e1e2e", ec=color, alpha=0.85)
    )

# Plota a pergunta
qx, qy = pergunta_2d[0]
ax.scatter(qx, qy, color="#ff6b6b", s=250, zorder=4, marker="*",
           edgecolors="white", linewidths=0.6)
ax.annotate(
    f"Pergunta:\n\"{pergunta}\"",
    (qx, qy), textcoords="offset points", xytext=(10, -30),
    fontsize=8.5, color="#ff9f9f",
    bbox=dict(boxstyle="round,pad=0.4", fc="#1e1e2e", ec="#ff6b6b", alpha=0.9)
)

# Legenda
legend_elements = [
    mpatches.Patch(color="#4a90d9", label="Chunk (vector DB)"),
    mpatches.Patch(color="#00c896", label="Chunk top-2 (contexto enviado ao LLM)"),
    plt.Line2D([0], [0], marker="*", color="w", markerfacecolor="#ff6b6b",
               markersize=12, label="Vetor pergunta"),
    plt.Line2D([0], [0], color="#f0a500", linestyle="--", label="Similaridade de cosseno"),
]
ax.legend(handles=legend_elements, loc="upper left",
          facecolor="#1e1e2e", edgecolor="#444", labelcolor="#cdd6f4", fontsize=8.5)

var_explained = pca.explained_variance_ratio_
ax.set_xlabel(f"PC1 ({var_explained[0]*100:.1f}% variância)", fontsize=9)
ax.set_ylabel(f"PC2 ({var_explained[1]*100:.1f}% variância)", fontsize=9)
ax.set_title("Espaço Vetorial RAG — Chunks vs. Pergunta (PCA 2D)", color="#cdd6f4", fontsize=13, pad=14)
ax.grid(color="#222", linestyle="--", linewidth=0.5, alpha=0.6)

plt.tight_layout()
plt.savefig("scripts/rag_vectors.png", dpi=150, bbox_inches="tight")
print("Gráfico salvo em scripts/rag_vectors.png")
plt.show()
