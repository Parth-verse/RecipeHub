/**
 * recipes.js - Public recipe catalog browsing, multi-criteria search, and sorting
 */

let activeCategory = 'All';
let activeSearch = '';
let activeMinRating = '';
let activeSort = 'rating';

document.addEventListener('DOMContentLoaded', () => {
    const urlParams = new URLSearchParams(window.location.search);
    const initialSearch = urlParams.get('search');
    const initialCategory = urlParams.get('category');
    const initialSort = urlParams.get('sort');

    if (initialSearch) {
        activeSearch = initialSearch;
        document.getElementById('recipe-search-input').value = initialSearch;
    }

    if (initialCategory) {
        activeCategory = initialCategory;
        updateCategoryButtonsUI(initialCategory);
    }

    if (initialSort) {
        activeSort = initialSort;
        const sortEl = document.getElementById('filter-sort');
        if (sortEl) sortEl.value = initialSort;
    }

    loadCatalogRecipes();

    const searchForm = document.getElementById('recipes-search-form');
    if (searchForm) {
        searchForm.addEventListener('submit', (e) => {
            e.preventDefault();
            activeSearch = document.getElementById('recipe-search-input').value.trim();
            loadCatalogRecipes();
        });
    }

    const clearBtn = document.getElementById('btn-clear-search');
    if (clearBtn) {
        clearBtn.addEventListener('click', resetFilters);
    }

    const minRatingEl = document.getElementById('filter-min-rating');
    if (minRatingEl) {
        minRatingEl.addEventListener('change', (e) => {
            activeMinRating = e.target.value;
            loadCatalogRecipes();
        });
    }

    const sortEl = document.getElementById('filter-sort');
    if (sortEl) {
        sortEl.addEventListener('change', (e) => {
            activeSort = e.target.value;
            loadCatalogRecipes();
        });
    }
});

async function loadCatalogRecipes() {
    const grid = document.getElementById('recipe-catalog-grid');
    const countBadge = document.getElementById('results-count-badge');
    if (!grid) return;

    grid.innerHTML = '<p style="text-align:center; color: var(--text-muted); grid-column: 1/-1;">Loading recipes...</p>';

    try {
        const params = new URLSearchParams();
        if (activeSearch) params.set('search', activeSearch);
        if (activeCategory && activeCategory !== 'All') params.set('category', activeCategory);
        if (activeMinRating) params.set('minRating', activeMinRating);
        if (activeSort) params.set('sort', activeSort);

        const queryString = params.toString();
        const url = queryString ? `/api/recipes?${queryString}` : '/api/recipes';

        const res = await fetch(url);
        if (!res.ok) throw new Error('Failed to load recipes');
        const recipes = await res.json();

        if (countBadge) {
            countBadge.textContent = `${recipes.length} recipe${recipes.length === 1 ? '' : 's'} found`;
        }

        if (recipes.length === 0) {
            grid.innerHTML = `
                <div style="text-align: center; grid-column: 1/-1; padding: 40px 0;">
                    <p style="font-size: 1.1rem; color: var(--text-muted);">No matching approved recipes found.</p>
                    <button class="btn-secondary" style="margin-top: 15px;" onclick="resetFilters()">View All Recipes</button>
                </div>
            `;
            return;
        }

        grid.innerHTML = recipes.map(recipe => renderRecipeCard(recipe)).join('');
    } catch (err) {
        console.error('Error fetching recipes:', err);
        grid.innerHTML = '<p style="text-align:center; color: var(--status-rejected); grid-column: 1/-1;">Error loading recipes.</p>';
    }
}

function setCategoryFilter(category) {
    activeCategory = category;
    updateCategoryButtonsUI(category);
    loadCatalogRecipes();
}

function updateCategoryButtonsUI(category) {
    document.querySelectorAll('.cat-pill').forEach(btn => {
        btn.classList.toggle('active', btn.textContent.trim().toLowerCase() === category.toLowerCase());
    });
}

function resetFilters() {
    activeSearch = '';
    activeCategory = 'All';
    activeMinRating = '';
    activeSort = 'rating';
    document.getElementById('recipe-search-input').value = '';
    const minRatingEl = document.getElementById('filter-min-rating');
    if (minRatingEl) minRatingEl.value = '';
    const sortEl = document.getElementById('filter-sort');
    if (sortEl) sortEl.value = 'rating';
    updateCategoryButtonsUI('All');
    loadCatalogRecipes();
}

function renderRecipeCard(recipe) {
    const imgUrl = recipe.imageUrl || window.DEFAULT_RECIPE_IMAGE;
    const ratingDisplay = recipe.averageRating && recipe.averageRating > 0
        ? `<span class="star">★</span> ${Number(recipe.averageRating).toFixed(1)}`
        : `<span style="color: var(--text-muted); font-weight: normal;">No ratings</span>`;

    return `
        <div class="recipe-card">
            <img src="${escapeHtml(imgUrl)}" alt="${escapeHtml(recipe.title)}" class="recipe-card-img" onerror="handleImageError(this)" />
            <div class="recipe-card-body">
                <div class="recipe-meta-top">
                    <span class="card-category">${escapeHtml(recipe.category || 'General')}</span>
                    <div class="card-rating">${ratingDisplay}</div>
                </div>
                <a href="recipe-details.html?id=${recipe.id}" class="recipe-card-title">${escapeHtml(recipe.title)}</a>
                <p class="recipe-card-desc">${escapeHtml(recipe.description || 'Delicious home-cooked recipe.')}</p>
                <div class="recipe-card-footer">
                    <span>By ${escapeHtml(recipe.authorName || 'Chef')}</span>
                    <a href="recipe-details.html?id=${recipe.id}" class="btn-primary" style="padding: 6px 14px; font-size: 0.82rem;">View Recipe</a>
                </div>
            </div>
        </div>
    `;
}
