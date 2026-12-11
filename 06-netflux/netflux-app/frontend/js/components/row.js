import { createMovieCard } from './movieCard.js';

export function createRow(title, movies, viewAllHref) {
  const section = document.createElement('div');
  section.className = 'row-section';

  const header = document.createElement('div');
  header.className = 'row-header';

  const label = document.createElement('h2');
  label.className = 'row-title';
  label.textContent = title;
  header.appendChild(label);

  if (viewAllHref) {
    const viewAll = document.createElement('a');
    viewAll.className = 'row-view-all';
    viewAll.href = viewAllHref;
    viewAll.textContent = 'View All';
    header.appendChild(viewAll);
  }

  section.appendChild(header);

  const wrapper = document.createElement('div');
  wrapper.className = 'row-wrapper';

  const leftArrow = document.createElement('button');
  leftArrow.className = 'row-arrow row-arrow--left';
  leftArrow.textContent = '‹';
  leftArrow.style.display = 'none';

  const track = document.createElement('div');
  track.className = 'row-track';

  for (const movie of movies) {
    track.appendChild(createMovieCard(movie));
  }

  const rightArrow = document.createElement('button');
  rightArrow.className = 'row-arrow row-arrow--right';
  rightArrow.textContent = '›';

  wrapper.appendChild(leftArrow);
  wrapper.appendChild(track);
  wrapper.appendChild(rightArrow);
  section.appendChild(wrapper);

  function updateArrows() {
    leftArrow.style.display = track.scrollLeft <= 0 ? 'none' : 'flex';
    const atEnd = track.scrollLeft + track.clientWidth >= track.scrollWidth - 1;
    rightArrow.style.display = atEnd ? 'none' : 'flex';
  }

  leftArrow.addEventListener('click', () => {
    track.scrollBy({ left: -600, behavior: 'smooth' });
  });

  rightArrow.addEventListener('click', () => {
    track.scrollBy({ left: 600, behavior: 'smooth' });
  });

  track.addEventListener('scroll', updateArrows);

  // Update arrows after images load
  requestAnimationFrame(updateArrows);

  return section;
}
