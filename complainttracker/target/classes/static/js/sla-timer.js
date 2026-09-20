function formatRemaining(ms) {
    const overdue = ms < 0;
    const abs = Math.abs(ms);
    const days = Math.floor(abs / 86400000);
    const hours = Math.floor((abs % 86400000) / 3600000);
    const minutes = Math.floor((abs % 3600000) / 60000);
    const seconds = Math.floor((abs % 60000) / 1000);

    let str = '';
    if (days > 0) str += days + 'd ';
    str += hours + 'h ' + minutes + 'm ' + seconds + 's';
    return overdue ? 'Overdue by ' + str : str + ' left';
}

function updateTimers() {
    document.querySelectorAll('.sla-timer').forEach(el => {
        const deadline = new Date(el.dataset.deadline).getTime();
        const remaining = deadline - Date.now();
        el.textContent = formatRemaining(remaining);
        el.classList.toggle('overdue', remaining < 0);
        el.classList.toggle('urgent', remaining > 0 && remaining < 3 * 3600000);
    });
}

document.addEventListener('DOMContentLoaded', () => {
    updateTimers();
    setInterval(updateTimers, 1000);
});