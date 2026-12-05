/*******************************************************************************
 * Copyright 2013 AppGlu, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 ******************************************************************************/
package io.github.adrianer.trekepisodeguide.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.github.adrianer.trekepisodeguide.util.StringUtils;

public class Episode implements Serializable {

    private static final long serialVersionUID = 2L;

    private int id;

    private String code;

    private String stardateSection;

    private String stardateDisplay;

    private Float stardateSort;

    private String titleSort;

    private String titleDisplay;

    private String airdateSection;

    private String airdateDisplay;

    private Long airdateSort;

    private String description;

    private ArrayList<String> imageUrls = new ArrayList<String>();

    public Episode() {
    }

    public Episode(int id) {
        this.id = id;
    }

    public boolean getTitleFirstLetterIsANumber() {
        if (this.titleSort == null || this.titleSort.length() == 0) {
            return false;
        }
        return Character.isDigit(this.titleSort.charAt(0));
    }

    public boolean getTitleFirstLetterIsALetter() {
        if (this.titleSort == null || this.titleSort.length() == 0) {
            return false;
        }
        return Character.isLetter(this.titleSort.charAt(0));
    }

    public String getTitleFirstLetter() {
        if (this.titleSort == null || this.titleSort.length() == 0) {
            return null;
        }
        return this.titleSort.substring(0, 1).toUpperCase(Locale.US);
    }

    public int getImageCount() {
        return this.imageUrls.size();
    }

    public boolean hasImageUrlAtIndex(int index) {
        return StringUtils.isNotEmpty(this.getImageUrlAtIndex(index));
    }

    public String getImageUrlAtIndex(int index) {
        if (index < 0 || index >= this.imageUrls.size()) {
            return null;
        }
        return this.imageUrls.get(index);
    }

    public boolean hasThumbnailUrlAtIndex(int index) {
        return this.hasImageUrlAtIndex(index);
    }

    public String getThumbnailUrlAtIndex(int index) {
        return this.getImageUrlAtIndex(index);
    }

    public boolean isValid() {
        return StringUtils.isNotEmpty(this.code) && StringUtils.isNotEmpty(this.titleSort);
    }

    private String[] getCodeInParts() {
        if (StringUtils.isEmpty(this.code)) {
            return null;
        }

        String[] parts = this.code.split("\\s");

        if (parts.length != 3) {
            return null;
        }
        return parts;
    }

    public String getSeries() {
        String[] parts = this.getCodeInParts();
        return parts == null ? "" : parts[0];
    }

    public String getSeason() {
        String[] parts = this.getCodeInParts();
        return parts == null ? "" : parts[1];
    }

    public String getEpisode() {
        String[] parts = this.getCodeInParts();
        return parts == null ? "" : parts[2];
    }

    public int getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getStardateSection() {
        return stardateSection;
    }

    public String getStardateDisplay() {
        if (StringUtils.isEmpty(this.stardateDisplay)) {
            return "UNKNOWN";
        }
        return stardateDisplay;
    }

    public Float getStardateSort() {
        return this.stardateSort;
    }

    public String getTitleSort() {
        if (titleSort == null) {
            return "";
        }
        return titleSort;
    }

    public String getTitleDisplay() {
        if (titleDisplay == null) {
            return "";
        }
        return titleDisplay;
    }

    public String getAirdateSection() {
        return airdateSection;
    }

    public String getAirdateDisplay() {
        if (StringUtils.isEmpty(this.airdateDisplay)) {
            return "UNKNOWN";
        }
        return airdateDisplay;
    }

    public Long getAirdateSort() {
        return this.airdateSort;
    }

    public String getDescription() {
        if (StringUtils.isEmpty(this.description)) {
            return "";
        }
        return description;
    }

    public String getGridImageUrl() {
        return this.getImageUrlAtIndex(0);
    }

    public List<String> getImageUrls() {
        return this.imageUrls;
    }

    public void setId(int id) {
        this.id = id;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public void setStardateSection(String stardateSection) {
        this.stardateSection = stardateSection;
    }

    public void setStardateDisplay(String stardateDisplay) {
        this.stardateDisplay = stardateDisplay;
    }

    public void setStardateSort(Float stardateSort) {
        this.stardateSort = stardateSort;
    }

    public void setTitleSort(String titleSort) {
        this.titleSort = titleSort;
    }

    public void setTitleDisplay(String titleDisplay) {
        this.titleDisplay = titleDisplay;
    }

    public void setAirdateSection(String airdateSection) {
        this.airdateSection = airdateSection;
    }

    public void setAirdateDisplay(String airdateDisplay) {
        this.airdateDisplay = airdateDisplay;
    }

    public void setAirdateSort(Long airdateSort) {
        this.airdateSort = airdateSort;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setImageUrls(List<String> imageUrls) {
        this.imageUrls = new ArrayList<String>();
        if (imageUrls != null) {
            for (String imageUrl : imageUrls) {
                if (StringUtils.isNotEmpty(imageUrl)) {
                    this.imageUrls.add(imageUrl);
                }
            }
        }
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + id;
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (obj == null)
            return false;
        if (getClass() != obj.getClass())
            return false;
        Episode other = (Episode) obj;
        return id == other.id;
    }

    @Override
    public String toString() {
        return "Episode [" + titleDisplay + "]";
    }

}
