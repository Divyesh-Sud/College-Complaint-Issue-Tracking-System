// Checks photos before upload and shows small previews on the complaint form.
(function () {
    var input = document.getElementById('files');
    if (!input) return;

    var MAX_FILES = 3;
    var MAX_BYTES = 5 * 1024 * 1024;
    var note = document.getElementById('files-note');
    var preview = document.getElementById('files-preview');

    function clear() {
        input.value = '';
        preview.innerHTML = '';
    }

    input.addEventListener('change', function () {
        var files = Array.prototype.slice.call(input.files);
        note.textContent = '';
        preview.innerHTML = '';

        if (files.length > MAX_FILES) {
            note.textContent = 'Please choose at most ' + MAX_FILES + ' photos.';
            return clear();
        }
        for (var i = 0; i < files.length; i++) {
            if (files[i].size > MAX_BYTES) {
                note.textContent = '"' + files[i].name + '" is larger than 5 MB.';
                return clear();
            }
            if (!/^image\/(jpeg|png|gif|webp)$/.test(files[i].type)) {
                note.textContent = '"' + files[i].name + '" is not a JPG, PNG, GIF or WebP image.';
                return clear();
            }
        }
        files.forEach(function (file) {
            var img = document.createElement('img');
            img.src = URL.createObjectURL(file);
            img.alt = file.name;
            img.onload = function () { URL.revokeObjectURL(img.src); };
            preview.appendChild(img);
        });
    });
})();
